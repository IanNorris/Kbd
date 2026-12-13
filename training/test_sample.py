import io
import unittest

from sample import collect, MAX_ARTICLE_WORDS


class ArticleSplitTest(unittest.TestCase):
    def test_split(self):
        train, test = io.StringIO(), io.StringIO()
        articles = [("a mixed sample article " * 4) + str(i) for i in range(500)]
        seen = set()
        kept, held = collect(articles + ["too short", articles[0].upper()], seen, train, test)
        self.assertEqual(len(articles), kept)
        self.assertTrue(0 < held < kept)
        self.assertEqual(held, len(test.getvalue().splitlines()))
        self.assertTrue(set(train.getvalue().splitlines()).isdisjoint(test.getvalue().splitlines()))
        self.assertEqual(collect(articles, seen, train, test), (0, 0))
        repeat = io.StringIO()
        collect(reversed(articles), set(), io.StringIO(), repeat)
        self.assertEqual(set(test.getvalue().splitlines()), set(repeat.getvalue().splitlines()))

    def test_article_limit(self):
        output = io.StringIO()
        collect(["word " * (MAX_ARTICLE_WORDS + 1)], set(), output, output)
        self.assertEqual(len(output.getvalue().split()), MAX_ARTICLE_WORDS)


if __name__ == "__main__":
    unittest.main()
