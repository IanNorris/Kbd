"""Stream selected local archives into disjoint training and evaluation sets."""
import argparse
from concurrent.futures import ThreadPoolExecutor
import hashlib
from pathlib import Path
import subprocess

# Bound each source independently so long reference articles cannot dominate by volume.
SOURCES = {
    "english": [
        ("wikipedia_en_all_mini_", 20_000),
        ("wikibooks_en_all_nopic_", 7_000),
        ("cooking.stackexchange.com_en_all_", 4_000),
    ],
    "technical": [
        ("electronics.stackexchange.com_en_all_", 10_000),
        ("raspberrypi.stackexchange.com_en_all_", 4_000),
        ("arduino.stackexchange.com_en_all_", 3_000),
        ("devdocs_en_cpp_", 4_000),
        ("devdocs_en_python_", 2_000),
        ("devdocs_en_bash_", 500),
        ("devdocs_en_git_", 500),
    ],
}
PARALLEL_ARCHIVES = 4
HOLDOUT_EVERY = 20
MAX_ARTICLE_WORDS = 800
MIN_ARTICLE_WORDS = 12


def collect(lines, seen, train, test):
    kept = held = 0
    for line in lines:
        words = line.split()[:MAX_ARTICLE_WORDS]
        if len(words) < MIN_ARTICLE_WORDS:
            continue
        article = " ".join(words)
        digest = hashlib.sha256(article.casefold().encode()).digest()
        if digest in seen:
            continue
        seen.add(digest)
        holdout = int.from_bytes(digest, "big") % HOLDOUT_EVERY == 0
        print(article, file=test if holdout else train)
        kept += 1
        held += int(holdout)
    return kept, held


def extract(extractor, archive, limit, destination):
    print(f"Reading {archive.name}", flush=True)
    command = [str(extractor.resolve()), str(archive), str(limit)]
    with destination.open("wb") as articles:
        subprocess.run(command, stdout=articles, check=True)


def schedule(pool, extractor, root, output):
    jobs = {}
    for group, sources in SOURCES.items():
        jobs[group] = []
        for prefix, limit in sources:
            matches = sorted(root.glob(prefix + "*.zim"))
            if not matches:
                print(f"Skipping missing {prefix}*.zim", flush=True)
                continue
            archive = matches[-1]
            destination = output / (prefix + "articles")
            job = pool.submit(extract, extractor, archive, limit, destination)
            jobs[group].append((job, archive, limit, destination))
    return jobs


def sample(extractor, root, output):
    seen = set()
    output.mkdir(parents=True, exist_ok=True)
    with ThreadPoolExecutor(PARALLEL_ARCHIVES) as pool, (output / "sources.tsv").open("w", encoding="utf-8") as manifest:
        print("group", "archive", "limit", "kept", "held_out", sep="\t", file=manifest)
        # Collect in source order to make cross-archive deduplication reproducible.
        for group, jobs in schedule(pool, extractor, root, output).items():
            with (output / f"{group}.train").open("w", encoding="utf-8") as train, \
                    (output / f"{group}.test").open("w", encoding="utf-8") as test:
                for job, archive, limit, destination in jobs:
                    job.result()
                    with destination.open(encoding="utf-8") as articles:
                        kept, held = collect(articles, seen, train, test)
                    print(group, archive.name, limit, kept, held, sep="\t", file=manifest, flush=True)
                if not train.tell() or not test.tell():
                    raise RuntimeError(f"Insufficient {group} documents for a split")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("extractor", "root", "output"):
        parser.add_argument(name, type=Path)
    args = parser.parse_args()
    sample(args.extractor, args.root, args.output)
