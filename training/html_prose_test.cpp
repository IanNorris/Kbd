#include "html_prose.hpp"

#include <iostream>
#include <stdexcept>

namespace {

void expect(std::string_view html, std::string_view expected) {
    const auto actual = zim_prose::extractHtml(html);
    if (actual != expected) {
        throw std::runtime_error("unexpected prose: " + actual);
    }
}

void extractsVisibleParagraphs() {
    expect(R"HTML(
        <html><head><title>Not prose</title></head><body>
        <nav><p>Links</p></nav>
        <p>A&nbsp;shelf has <a href="/chairs">chairs</a> &amp; tables.<br>It is tall.</p>
        <p>Keep this<script>ignored()</script><span hidden>hidden</span> sentence.</p>
        <p>A <code>bad()</code> and <span typeof="mw:Transclusion">template</span> example.</p>
        <p>Café&#x2028;articles use UTF-8.</p>
        <p><a>Books</a> | <a>Authors</a> | <a>Index</a></p>
        <p>Table of Contents:</p>
        <footer><p>Copyright</p></footer></body></html>
    )HTML", "A shelf has chairs & tables. It is tall. Keep this sentence. "
        "A and example. Café articles use UTF-8.");
}

void respectsContentContainers() {
    expect(R"HTML(
        <p>Menu</p><div class="mw-parser-output"><p>The page.</p>
        <div class="infobox"><p>Excluded.</p></div></div><p>Copyright</p>
    )HTML", "The page.");

    expect(R"HTML(
        <p>Menu</p><div class="js-post-body s-prose"><p>What is the voltage?</p></div>
        <div class="comment-body"><p>Comment text.</p></div>
        <div class="s-prose js-post-body"><p>Here is the answer.</p></div>
    )HTML", "What is the voltage? Here is the answer.");
}

} // namespace

int main() {
    try {
        extractsVisibleParagraphs();
        respectsContentContainers();
        expect("<table><tr><td><p>Only a table</p></td></tr></table>", "");
        expect("<p> \r\n &#xA0; </p>", "");
    } catch (const std::exception& error) {
        std::cerr << error.what() << '\n';
        return 1;
    }
}
