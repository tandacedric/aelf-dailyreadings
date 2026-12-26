/*
 * What the reader highlighted, in the Bible as well as in the mass and the offices.
 *
 * A highlight is stored as the place of its first and last characters: the number of a line, and the
 * number of characters before it in this line, without the verse numbers. In the Bible, the number of
 * a line is its verse. Elsewhere, it is its position in the page. The text itself is stored too: it
 * finds the highlight back when the page changed.
 *
 * The application owns the highlights: this file only draws them and describes what is selected.
 */
var AelfHighlights = (function() {
    'use strict';

    var COLORS = ['yellow', 'orange', 'pink', 'purple', 'blue', 'green'];

    var highlights = {};
    var opened = null;

    /*
     * Places
     */

    function get_lines() {
        var is_bible = document.body.classList.contains('bible-chapter');
        var elements = document.querySelectorAll(is_bible ? '[id^="verse-"]' : '#reading-title, .line[id]');
        return Array.prototype.map.call(elements, function(element, index) {
            return { element: element, number: is_bible ? parseInt(element.id.slice(6), 10) || 0 : index };
        });
    }

    /*
     * All the texts which may be highlighted, in order. The verses may be split: "13a" and "13b" are
     * both parts of the verse 13.
     */
    function get_texts() {
        var texts = [];
        var lengths = {};
        get_lines().forEach(function(line) {
            var walker = document.createTreeWalker(line.element, NodeFilter.SHOW_TEXT);
            while (walker.nextNode()) {
                var node = walker.currentNode;
                if (node.parentElement.closest('.verse')) {
                    continue;
                }
                var start = lengths[line.number] || 0;
                texts.push({ node: node, line: line.element, number: line.number, start: start });
                lengths[line.number] = start + node.data.length;
            }
        });
        return texts;
    }

    // A place in the page: from a character of a text to a character of another one
    function make_place(first, from, last, to) {
        return { first: first, from: from, last: last, to: to };
    }

    function is_before(index_1, offset_1, index_2, offset_2) {
        return index_1 < index_2 || (index_1 === index_2 && offset_1 < offset_2);
    }

    // The part of each text which is in this place
    function get_pieces(texts, place) {
        var pieces = [];
        for (var i = place.first; i <= place.last; i++) {
            var from = i === place.first ? place.from : 0;
            var to = i === place.last ? place.to : texts[i].node.data.length;
            if (from < to) {
                pieces.push({ text: texts[i], from: from, to: to });
            }
        }
        return pieces;
    }

    function get_content(texts, place) {
        var content = '';
        var line = null;
        get_pieces(texts, place).forEach(function(piece) {
            if (line && piece.text.line !== line) {
                content += ' ';
            }
            line = piece.text.line;
            content += piece.text.node.data.slice(piece.from, piece.to);
        });
        return content.replace(/\s+/g, ' ').trim();
    }

    // Remove the blanks around the place
    function trim_place(texts, place) {
        var first = place.first, from = place.from, last = place.last, to = place.to;
        while (is_before(first, from, last, to)) {
            if (from >= texts[first].node.data.length) {
                first++;
                from = 0;
            } else if (/\s/.test(texts[first].node.data[from])) {
                from++;
            } else {
                break;
            }
        }
        while (is_before(first, from, last, to)) {
            if (to === 0) {
                last--;
                to = texts[last].node.data.length;
            } else if (/\s/.test(texts[last].node.data[to - 1])) {
                to--;
            } else {
                break;
            }
        }
        return is_before(first, from, last, to) ? make_place(first, from, last, to) : null;
    }

    function get_range_place(texts, range) {
        var place = null;
        texts.forEach(function(text, index) {
            if (!range.intersectsNode(text.node)) {
                return;
            }
            var from = range.startContainer === text.node ? range.startOffset : 0;
            var to = range.endContainer === text.node ? range.endOffset : text.node.data.length;
            if (from < to) {
                place = place ? make_place(place.first, place.from, index, to) : make_place(index, from, index, to);
            }
        });
        return place && trim_place(texts, place);
    }

    function without_blanks(text) {
        return text.replace(/\s+/g, '');
    }

    // Find a text from its content. When it is there more than once, look at what is before it.
    function find_quote(texts, quote) {
        var characters = '';
        var places = [];
        texts.forEach(function(text, index) {
            for (var i = 0; i < text.node.data.length; i++) {
                if (!/\s/.test(text.node.data[i])) {
                    characters += text.node.data[i];
                    places.push([index, i]);
                }
            }
        });

        var searched = without_blanks(quote.exact || '');
        var before = without_blanks(quote.prefix || '');
        var found = -1;
        for (var at = characters.indexOf(searched); searched && at >= 0; at = characters.indexOf(searched, at + 1)) {
            if (found < 0) {
                found = at;
            }
            if (before && characters.slice(0, at).slice(-before.length) === before) {
                found = at;
                break;
            }
        }
        if (found < 0) {
            return null;
        }
        var first = places[found];
        var last = places[found + searched.length - 1];
        return make_place(first[0], first[1], last[0], last[1] + 1);
    }

    function get_highlight_place(texts, highlight) {
        var range = highlight.range;
        var place = null;
        texts.forEach(function(text, index) {
            var length = text.node.data.length;
            if (!place && text.number === range.startVerse && range.startOffset < text.start + length) {
                place = make_place(index, Math.max(0, range.startOffset - text.start), index, 0);
            }
            if (place && text.number === range.endVerse && range.endOffset > text.start) {
                place.last = index;
                place.to = Math.min(length, range.endOffset - text.start);
            }
        });
        if (place && without_blanks(get_content(texts, place)) === without_blanks(highlight.textQuote.exact)) {
            return place;
        }
        return find_quote(texts, highlight.textQuote);
    }

    // What the application stores
    function describe(texts, place) {
        var first = texts[place.first];
        var last = texts[place.last];
        var end = texts.length - 1;
        return {
            range: {
                startVerse: first.number,
                startOffset: first.start + place.from,
                endVerse: last.number,
                endOffset: last.start + place.to
            },
            textQuote: {
                exact: get_content(texts, place),
                prefix: get_content(texts, make_place(Math.max(0, place.first - 4), 0, place.first, place.from)).slice(-30),
                suffix: get_content(texts, make_place(place.last, place.to, Math.min(end, place.last + 4), texts[Math.min(end, place.last + 4)].node.data.length)).slice(0, 30)
            }
        };
    }

    /*
     * Drawing
     */

    function get_marks(id) {
        return document.querySelectorAll('mark.aelf-bookmark[data-highlight="' + id + '"]');
    }

    function draw_highlight(highlight) {
        var texts = get_texts();
        var place = get_highlight_place(texts, highlight);
        if (!place) {
            return;
        }
        var color = COLORS.indexOf(highlight.colorKey) >= 0 ? highlight.colorKey : COLORS[0];
        var pieces = get_pieces(texts, place).filter(function(piece) {
            return piece.text.node.data.slice(piece.from, piece.to).trim();
        });
        // Splitting a text does not change the previous ones: start from the end
        for (var i = pieces.length - 1; i >= 0; i--) {
            var node = pieces[i].text.node;
            if (pieces[i].to < node.data.length) {
                node.splitText(pieces[i].to);
            }
            if (pieces[i].from > 0) {
                node = node.splitText(pieces[i].from);
            }
            var mark = document.createElement('mark');
            mark.className = 'aelf-bookmark aelf-bm-' + color;
            mark.classList.toggle('opened', highlight.id === opened);
            mark.classList.toggle('annotated', i === pieces.length - 1 && !!highlight.note);
            mark.dataset.highlight = highlight.id;
            node.parentNode.insertBefore(mark, node);
            mark.appendChild(node);
        }
    }

    function draw() {
        document.querySelectorAll('mark.aelf-bookmark').forEach(function(mark) {
            while (mark.firstChild) {
                mark.parentNode.insertBefore(mark.firstChild, mark);
            }
            mark.parentNode.removeChild(mark);
        });
        get_lines().forEach(function(line) { line.element.normalize(); });

        // A highlight may be a part of a larger one: draw it over
        Object.keys(highlights).map(function(id) { return highlights[id]; }).sort(function(a, b) {
            return b.textQuote.exact.length - a.textQuote.exact.length;
        }).forEach(draw_highlight);

        // The words followed by the voice moved
        if (typeof speaking_words !== 'undefined') {
            speaking_words = null;
        }
    }

    function set_opened(id) {
        opened = id || null;
        document.querySelectorAll('mark.aelf-bookmark').forEach(function(mark) {
            mark.classList.toggle('opened', mark.dataset.highlight === opened);
        });
        show_opened();
    }

    // The bar of the colors must not hide the text
    function show_opened() {
        var marks = opened ? get_marks(opened) : [];
        if (marks.length > 0 && marks[marks.length - 1].getBoundingClientRect().bottom > window.innerHeight) {
            marks[marks.length - 1].scrollIntoView({ block: 'end', behavior: 'smooth' });
        }
    }

    window.addEventListener('resize', show_opened);

    /*
     * Actions
     */

    function find_same(texts, place) {
        return Object.keys(highlights).find(function(id) {
            var other = get_highlight_place(texts, highlights[id]);
            return other && other.first === place.first && other.from === place.from && other.last === place.last && other.to === place.to;
        });
    }

    function create(texts, place) {
        var same = place && find_same(texts, place);
        if (same) {
            AelfPage.onHighlightOpened(same);
        } else {
            AelfPage.onHighlightCreated(place ? JSON.stringify(describe(texts, place)) : '');
        }
    }

    document.addEventListener('click', function(event) {
        var selection = window.getSelection();
        if (!window.AelfPage || event.target.closest('a') || (selection && !selection.isCollapsed)) {
            return;
        }
        var mark = event.target.closest('mark.aelf-bookmark');
        var number = event.target.closest('.verse');
        if (mark) {
            AelfPage.onHighlightOpened(mark.dataset.highlight);
        } else if (number) {
            // The number stands for the whole verse
            var range = document.createRange();
            range.selectNodeContents(number.closest('[id]'));
            var texts = get_texts();
            create(texts, get_range_place(texts, range));
        } else if (opened) {
            AelfPage.onHighlightOpened('');
        } else {
            return;
        }
        event.stopPropagation();
    }, true);

    return {
        // Replace everything, when the page is loaded
        load: function(list, target) {
            list.forEach(function(highlight) { highlights[highlight.id] = highlight; });
            draw();

            var marks = target ? get_marks(target) : [];
            if (marks.length > 0) {
                marks[0].scrollIntoView({ block: 'center' });
                marks.forEach(function(mark) { mark.classList.add('flash'); });
            }
            document.documentElement.classList.remove('target-pending');
        },

        set: function(highlight) {
            highlights[highlight.id] = highlight;
            draw();
        },

        remove: function(id) {
            delete highlights[id];
            draw();
        },

        open: set_opened,

        add_selection: function() {
            var selection = window.getSelection();
            var texts = get_texts();
            create(texts, selection && selection.rangeCount > 0 ? get_range_place(texts, selection.getRangeAt(0)) : null);
        },

        /*
         * Once a highlight has its final color, the ones of the same color it touches are parts of
         * it. Selecting a little more text makes it longer.
         */
        merge: function(id) {
            var highlight = highlights[id];
            var texts = get_texts();
            var place = highlight && get_highlight_place(texts, highlight);
            if (!place) {
                return null;
            }
            var merged = [];
            var is_changed = true;
            while (is_changed) {
                is_changed = false;
                Object.keys(highlights).forEach(function(other_id) {
                    var other = other_id !== id && merged.indexOf(other_id) < 0 && highlights[other_id].colorKey === highlight.colorKey
                        && get_highlight_place(texts, highlights[other_id]);
                    if (!other || !is_before(place.first, place.from, other.last, other.to) || !is_before(other.first, other.from, place.last, place.to)) {
                        return;
                    }
                    if (is_before(other.first, other.from, place.first, place.from)) {
                        place = make_place(other.first, other.from, place.last, place.to);
                    }
                    if (is_before(place.last, place.to, other.last, other.to)) {
                        place = make_place(place.first, place.from, other.last, other.to);
                    }
                    merged.push(other_id);
                    is_changed = true;
                });
            }
            if (merged.length === 0) {
                return null;
            }
            var result = describe(texts, place);
            result.merged = merged;
            return result;
        }
    };
})();

if (typeof current_highlights !== 'undefined') {
    AelfHighlights.load(current_highlights, target_highlight);
}

// In any case, never leave the page hidden
setTimeout(function() {
    document.documentElement.classList.remove('target-pending');
}, 500);
