/*
 * Follow the voice in the text: the line being read stands out, and a marker goes from a word to
 * the next one.
 *
 * The marker is behind the text. The text itself is never changed: the selection and the bookmarks
 * rely on it.
 */

var speaking_elements = [];
var speaking_words = null;
var last_said = { index: -1, position: -1 };
var word_marker = null;
var last_touch_time = 0;

document.addEventListener('touchmove', function() {
    last_touch_time = Date.now();
}, { passive: true });

/*
 * Replace the colors and the font, without loading the page again
 */
function set_style(css) {
    document.getElementById('page-css').textContent = css;
    hide_word();
}

/*
 * Highlight the lines being read. The list is empty when this page is not being read.
 */
function set_speaking(ids) {
    var i;
    for (i = 0; i < speaking_elements.length; i++) {
        speaking_elements[i].classList.remove('speaking');
    }

    speaking_elements = [];
    for (i = 0; i < ids.length; i++) {
        var element = document.getElementById(ids[i]);
        if (element) {
            element.classList.add('speaking');
            speaking_elements.push(element);
        }
    }
    speaking_words = null;
    last_said = { index: -1, position: -1 };
    hide_word();

    if (speaking_elements.length > 0) {
        keep_visible(
            speaking_elements[0].getBoundingClientRect().top,
            speaking_elements[speaking_elements.length - 1].getBoundingClientRect().bottom
        );
    }
}

/*
 * Keep the voice in the visible area, unless the reader is moving the page
 */
function keep_visible(top, bottom) {
    if (Date.now() - last_touch_time < 4000) {
        return;
    }
    if (top < window.innerHeight * 0.1 || bottom > window.innerHeight * 0.72) {
        window.scrollBy({ top: top - window.innerHeight * 0.3, behavior: 'smooth' });
    }
}

/*
 * Words
 */

function normalize_word(word) {
    return word.toLowerCase().normalize('NFD').replace(/[^a-z0-9œæ]/g, '');
}

/*
 * Same cleaning as "SpeechText.kt", for the places to match: these marks are not said
 */
function clean_text(text) {
    return text.replace(/[*+†\[\]]/g, '').replace(/(^|\s)[RV]\s?\/\s*/g, ' ').replace(/\s+/g, ' ').trimStart();
}

/*
 * The block a text belongs to. Unlike blocks, the inline elements may start or stop in the middle of
 * a word: underlined syllables of the psalms, bookmarks, ...
 */
function get_block(node) {
    var element = node.parentElement;
    while (element.parentElement && getComputedStyle(element).display.indexOf('inline') === 0) {
        element = element.parentElement;
    }
    return element;
}

/*
 * List the words of the lines being read, in order, with their place in the page and their place in
 * what is said. A word may be made of several nodes.
 */
function list_words() {
    var words = [];
    var position = 0;
    for (var i = 0; i < speaking_elements.length; i++) {
        var walker = document.createTreeWalker(speaking_elements[i], NodeFilter.SHOW_TEXT | NodeFilter.SHOW_ELEMENT);
        var text = '';
        var places = [];
        var block = null;
        while (walker.nextNode()) {
            var node = walker.currentNode;
            var is_break = node.nodeName === 'BR';
            if (!is_break && (node.nodeType !== Node.TEXT_NODE || node.parentElement.closest('.verse, small, [aria-hidden="true"]'))) {
                continue;
            }
            // Blocks and line breaks separate the words like spaces do
            var node_block = is_break ? block : get_block(node);
            if (is_break || (block && node_block !== block)) {
                text += ' ';
                places.push(null);
            }
            block = node_block;
            if (is_break) {
                continue;
            }
            for (var j = 0; j < node.data.length; j++) {
                places.push([node, j]);
            }
            text += node.data;
        }

        var matcher = /[\p{L}\p{N}]+/gu;
        var match;
        while ((match = matcher.exec(text)) !== null) {
            words.push({
                text: normalize_word(match[0]),
                position: position + clean_text(text.slice(0, match.index)).length,
                first: places[match.index],
                last: places[match.index + match[0].length - 1]
            });
        }
        position += clean_text(text).trimEnd().length + 1;
    }
    return words;
}

/*
 * Find the word which is said at this position. The closest one is the right one, but the voice never
 * goes back: many words are repeated in the psalms.
 */
function find_word(parts, position) {
    var first = position > last_said.position ? last_said.index + 1 : 0;
    var best = -1;
    var best_distance = 90;
    for (var i = first; i + parts.length <= speaking_words.length; i++) {
        var distance = Math.abs(speaking_words[i].position - position);
        if (distance < best_distance && parts.every(function(part, j) { return speaking_words[i + j].text === part; })) {
            best = i;
            best_distance = distance;
        }
    }
    return best;
}

/*
 * Move the marker to the word being said. "position" is its place in what is said.
 */
function set_word(word, position) {
    if (speaking_elements.length === 0) {
        return;
    }
    speaking_words = speaking_words || list_words();

    var parts = (word.match(/[\p{L}\p{N}]+/gu) || []).map(normalize_word);
    var best = parts.length > 0 ? find_word(parts, position) : -1;
    if (best < 0) {
        // Said but not written, like "au chapitre 8": wait for the next word
        return;
    }
    last_said = { index: best + parts.length - 1, position: position };

    var range = document.createRange();
    var last = speaking_words[last_said.index].last;
    range.setStart(speaking_words[best].first[0], speaking_words[best].first[1]);
    range.setEnd(last[0], last[1] + 1);
    show_word(range.getClientRects());
}

function show_word(rects) {
    if (rects.length === 0) {
        return;
    }
    // All the parts which are on the same line
    var left = rects[0].left, right = rects[0].right, top = rects[0].top, bottom = rects[0].bottom;
    for (var i = 1; i < rects.length; i++) {
        if (rects[i].top < bottom && rects[i].bottom > top) {
            left = Math.min(left, rects[i].left);
            right = Math.max(right, rects[i].right);
            top = Math.min(top, rects[i].top);
            bottom = Math.max(bottom, rects[i].bottom);
        }
    }

    if (!word_marker) {
        word_marker = document.createElement('div');
        word_marker.id = 'word-marker';
        word_marker.setAttribute('aria-hidden', 'true');
        document.documentElement.appendChild(word_marker);
    }
    var new_top = top + window.scrollY;
    // Slide on the line, but do not cross the page to go to the next one
    word_marker.classList.toggle('jump', !word_marker.classList.contains('visible') || Math.abs(new_top - (word_marker.marker_top || 0)) > 4);
    word_marker.marker_top = new_top;
    word_marker.style.transform = 'translate(' + (left + window.scrollX - 4) + 'px,' + (new_top - 1) + 'px)';
    word_marker.style.width = (right - left + 8) + 'px';
    word_marker.style.height = (bottom - top + 2) + 'px';
    word_marker.classList.add('visible');
    keep_visible(top, bottom);
}

function hide_word() {
    if (word_marker) {
        word_marker.classList.remove('visible');
    }
}

window.addEventListener('resize', hide_word);

/*
 * While listening, touching a line moves the voice there
 */
document.addEventListener('click', function(event) {
    if (!document.body.classList.contains('listening') || event.target.closest('a, .verse, mark.aelf-bookmark')) {
        return;
    }
    if (!window.getSelection().isCollapsed) {
        return;
    }
    var line = event.target.closest('.line[id]');
    if (line) {
        window.location.href = 'aelf:speech/' + encodeURIComponent(line.id);
    }
});

function set_listening(is_listening) {
    document.body.classList.toggle('listening', is_listening);
    if (!is_listening) {
        hide_word();
    }
}
