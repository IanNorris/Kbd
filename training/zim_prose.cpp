#include "html_prose.hpp"

#include <charconv>
#include <cstdint>
#include <iostream>
#include <stdexcept>
#include <string_view>
#include <zim/archive.h>
#include <zim/item.h>

namespace {

constexpr std::uint64_t MAX_BANDS = 32;
constexpr std::uint64_t BAND_BATCH = 64;

std::uint64_t number(std::string_view text) {
    std::uint64_t value = 0;
    auto parsed = std::from_chars(text.data(), text.data() + text.size(), value);
    if (parsed.ec != std::errc{} || parsed.ptr != text.data() + text.size()) {
        throw std::invalid_argument("LIMIT and OFFSET must be non-negative integers");
    }
    return value;
}

std::uint64_t titleIndex(std::uint64_t rank, std::uint64_t count) {
    const std::uint64_t bands = std::min(count, MAX_BANDS);
    const std::uint64_t width = count / bands;
    if (rank >= bands * width) return rank;
    // Look at one candidate in every band before batching adjacent titles to limit seeks.
    if (rank < bands) return rank * width;
    const std::uint64_t remainder = rank - bands;
    const std::uint64_t batchSize = bands * BAND_BATCH;
    const std::uint64_t start = 1 + (remainder / batchSize) * BAND_BATCH;
    const std::uint64_t length = std::min(BAND_BATCH, width - start);
    const std::uint64_t within = remainder % batchSize;
    return (within / length) * width + start + within % length;
}

bool htmlType(std::string_view type) {
    type = type.substr(0, type.find(';'));
    return type == "text/html" || type == "application/xhtml+xml";
}

bool ancillaryTitle(std::string_view title) {
    const std::size_t colon = title.find(':');
    if (colon == std::string_view::npos) return false;
    const std::string_view prefix = title.substr(0, colon);
    return prefix == "Book talk" || prefix == "Category" || prefix == "Category talk"
        || prefix == "File" || prefix == "File talk" || prefix == "Help" || prefix == "Help talk"
        || prefix == "MediaWiki" || prefix == "Portal" || prefix == "Special" || prefix == "Talk"
        || prefix == "Template" || prefix == "Template talk" || prefix == "User"
        || prefix == "User talk" || prefix == "Wikibooks" || prefix == "Wikipedia";
}

struct Counts {
    std::uint64_t accepted = 0;
    std::uint64_t redirects = 0;
    std::uint64_t ancillary = 0;
    std::uint64_t otherMime = 0;
    std::uint64_t withoutProse = 0;
};

void extractEntry(const zim::Entry& entry, Counts& counts) {
    if (entry.isRedirect()) {
        ++counts.redirects;
        return;
    }
    if (ancillaryTitle(entry.getTitle())) {
        ++counts.ancillary;
        return;
    }
    const zim::Item item = entry.getItem();
    if (!htmlType(item.getMimetype())) {
        ++counts.otherMime;
        return;
    }
    const zim::Blob data = item.getData();
    const std::string article = zim_prose::extractHtml({data.data(), static_cast<std::size_t>(data.size())});
    if (article.empty()) {
        ++counts.withoutProse;
        return;
    }
    std::cout << article << '\n';
    ++counts.accepted;
}

void extractArchive(const char* path, std::uint64_t limit, std::uint64_t offset) {
    const zim::Archive archive(path);
    const std::uint64_t count = archive.getArticleCount();
    if (offset > count) throw std::out_of_range("OFFSET exceeds the title-index size");

    Counts counts;
    std::uint64_t rank = offset;
    for (; rank < count && counts.accepted < limit; ++rank) {
        const auto index = static_cast<zim::entry_index_type>(titleIndex(rank, count));
        extractEntry(archive.getEntryByTitle(index), counts);
    }
    std::cout.flush();
    if (!std::cout) throw std::runtime_error("could not write article output");
    std::cerr << "accepted=" << counts.accepted << " scanned=" << rank - offset
        << " redirects=" << counts.redirects << " ancillary=" << counts.ancillary
        << " other_mime=" << counts.otherMime << " without_prose=" << counts.withoutProse
        << " next_offset=" << rank << " candidates=" << count << '\n';
}

} // namespace

int main(int argc, char** argv) {
    if (argc != 3 && argc != 4) {
        std::cerr << "Usage: zim-prose ARCHIVE LIMIT [OFFSET]\n";
        return 2;
    }

    try {
        std::ios::sync_with_stdio(false);
        extractArchive(argv[1], number(argv[2]), argc == 4 ? number(argv[3]) : 0);
    } catch (const std::exception& error) {
        std::cerr << "zim-prose: " << error.what() << '\n';
        return 1;
    }
}
