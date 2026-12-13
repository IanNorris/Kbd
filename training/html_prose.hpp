#ifndef KBD_TRAINING_HTML_PROSE_HPP
#define KBD_TRAINING_HTML_PROSE_HPP

#include <algorithm>
#include <cctype>
#include <initializer_list>
#include <limits>
#include <memory>
#include <string>
#include <string_view>
#include <vector>
#include <libxml/HTMLparser.h>
#include <libxml/xmlstring.h>

namespace zim_prose {

struct XmlFree {
    void operator()(xmlChar* value) const { xmlFree(value); }
};

inline std::string_view view(const xmlChar* value) {
    return value ? std::string_view(reinterpret_cast<const char*>(value)) : std::string_view{};
}

inline bool element(const xmlNode* node, std::string_view name) {
    return node->type == XML_ELEMENT_NODE && view(node->name) == name;
}

inline bool whitespace(char value) {
    return std::isspace(static_cast<unsigned char>(value)) != 0;
}

inline bool hasToken(std::string_view tokens, std::initializer_list<std::string_view> choices) {
    while (!tokens.empty()) {
        const auto first = std::find_if_not(tokens.begin(), tokens.end(), whitespace);
        const auto after = std::find_if(first, tokens.end(), whitespace);
        const auto token = tokens.substr(static_cast<std::size_t>(first - tokens.begin()),
            static_cast<std::size_t>(after - first));
        if (std::find(choices.begin(), choices.end(), token) != choices.end()) return true;
        tokens.remove_prefix(static_cast<std::size_t>(after - tokens.begin()));
    }
    return false;
}

inline bool attribute(const xmlNode* node, const char* name,
        std::initializer_list<std::string_view> choices) {
    std::unique_ptr<xmlChar, XmlFree> value(xmlGetProp(node, BAD_CAST name));
    return value && hasToken(view(value.get()), choices);
}

inline bool omitted(const xmlNode* node) {
    if (node->type != XML_ELEMENT_NODE) return false;
    if (hasToken(view(node->name), {"aside", "audio", "button", "canvas", "code", "dl",
            "figure", "figcaption", "footer", "form", "head", "header", "iframe", "input",
            "kbd", "math", "nav", "noscript", "object", "ol", "pre", "samp", "script",
            "select", "style", "svg", "table", "template", "textarea", "ul", "video", "xmp"})) {
        return true;
    }
    return xmlHasProp(node, BAD_CAST "hidden")
        || attribute(node, "aria-hidden", {"true"})
        || attribute(node, "role", {"banner", "complementary", "contentinfo", "navigation", "search"})
        || attribute(node, "typeof", {"mw:Transclusion"})
        || attribute(node, "id", {"catlinks", "footer", "toc", "sidebar"})
        || attribute(node, "class", {"ambox", "catlinks", "comment-body", "comments", "hatnote",
            "infobox", "metadata", "mw-editsection", "mw-empty-elt", "mw-reference-text",
            "mwe-math-element", "navbox", "noprint", "post-signature", "reference", "references",
            "reflist", "shortdescription", "sidebar", "toc", "user-card", "zim-footer"});
}

inline bool separator(int point) {
    return (point >= 0x09 && point <= 0x0D) || point == 0x20 || point == 0x85
        || point == 0xA0 || point == 0x1680 || (point >= 0x2000 && point <= 0x200A)
        || point == 0x2028 || point == 0x2029 || point == 0x202F || point == 0x205F
        || point == 0x3000;
}

struct Paragraph {
    std::string text;
    bool pendingSpace = false;
    unsigned int links = 0;

    void space() { pendingSpace = !text.empty(); }

    bool navigation() const {
        // Some archived books use ordinary paragraphs for their link bars and menus.
        return (links >= 2 && std::count(text.begin(), text.end(), '|') >= 2)
            || text == "Table of Contents" || text == "Table of Contents:"
            || text == "Main Page - Table of Contents" || text == "Choose your navigation!";
    }

    void append(std::string_view source) {
        while (!source.empty()) {
            int width = static_cast<int>(std::min<std::size_t>(source.size(), 4));
            int point = xmlGetUTF8Char(reinterpret_cast<const unsigned char*>(source.data()), &width);
            if (point < 0) {
                space();
                source.remove_prefix(1);
                continue;
            }
            if (separator(point) || point < 0x20 || (point >= 0x7F && point <= 0x9F)) {
                space();
            } else if (point != 0x200B && point != 0xFEFF) {
                if (pendingSpace) text += ' ';
                pendingSpace = false;
                text.append(source.data(), static_cast<std::size_t>(width));
            }
            source.remove_prefix(static_cast<std::size_t>(width));
        }
    }
};

inline void readText(const xmlNode* node, Paragraph& paragraph) {
    for (; node; node = node->next) {
        if (node->type == XML_TEXT_NODE || node->type == XML_CDATA_SECTION_NODE) {
            paragraph.append(view(node->content));
        } else if (omitted(node) || element(node, "br")) {
            paragraph.space();
        } else if (node->type == XML_ELEMENT_NODE) {
            if (element(node, "a")) ++paragraph.links;
            readText(node->children, paragraph);
        }
    }
}

inline void readParagraphs(const xmlNode* node, std::string& article) {
    for (; node; node = node->next) {
        if (node->type != XML_ELEMENT_NODE || omitted(node)) continue;
        if (element(node, "p")) {
            Paragraph paragraph;
            readText(node->children, paragraph);
            if (paragraph.text.empty() || paragraph.navigation()) continue;
            if (!article.empty()) article += ' ';
            article += paragraph.text;
        } else {
            readParagraphs(node->children, article);
        }
    }
}

struct Content {
    std::vector<const xmlNode*> discussions;
    std::vector<const xmlNode*> articles;
};

inline void findContent(const xmlNode* node, Content& content) {
    for (; node; node = node->next) {
        if (node->type != XML_ELEMENT_NODE || omitted(node)) continue;
        if (attribute(node, "class", {"js-post-body"})) {
            content.discussions.push_back(node);
        } else if (attribute(node, "class", {"mw-parser-output"})) {
            content.articles.push_back(node);
        } else {
            findContent(node->children, content);
        }
    }
}

inline const xmlNode* body(const xmlDoc* document) {
    const xmlNode* root = xmlDocGetRootElement(document);
    if (!root || element(root, "body")) return root;
    for (const xmlNode* node = root->children; node; node = node->next) {
        if (element(node, "body")) return node;
    }
    return nullptr;
}

inline std::string extractHtml(std::string_view html) {
    if (html.empty() || html.size() > static_cast<std::size_t>(std::numeric_limits<int>::max())) {
        return {};
    }
    constexpr int settings = HTML_PARSE_RECOVER | HTML_PARSE_NONET | HTML_PARSE_NOERROR
        | HTML_PARSE_NOWARNING | HTML_PARSE_COMPACT;
    std::unique_ptr<xmlDoc, decltype(&xmlFreeDoc)> document(
        htmlReadMemory(html.data(), static_cast<int>(html.size()), nullptr, "UTF-8", settings),
        &xmlFreeDoc);
    const xmlNode* container = document ? body(document.get()) : nullptr;
    if (!container) return {};

    // Keep MediaWiki pages and Stack Exchange posts clear of surrounding site chrome.
    Content content;
    findContent(container->children, content);
    const auto& scopes = content.discussions.empty() ? content.articles : content.discussions;
    std::string article;
    if (scopes.empty()) {
        readParagraphs(container->children, article);
    } else {
        for (const auto* scope : scopes) readParagraphs(scope->children, article);
    }
    return article;
}

} // namespace zim_prose

#endif
