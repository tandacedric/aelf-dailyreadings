/*
 * Notes: a small text editor. Everything goes through "document.execCommand": it is old, but it is
 * the only one which knows about "undo", the keyboards and the voice input.
 */

var note = document.getElementById('note');
var HIGHLIGHT = 'rgb(255, 230, 150)';

document.execCommand('defaultParagraphSeparator', false, 'div');

// Invisible character, needed to write outside of a highlighted text
var NOTHING = '\u200B';

function without_marks(text) {
    return text.split(NOTHING).join('');
}

function is_empty() {
    return without_marks(note.innerText).trim() === '' && !note.querySelector('li, blockquote, h2');
}

function on_change() {
    note.classList.toggle('empty', is_empty());
    AelfEditor.onChange(is_empty() ? '' : without_marks(note.innerHTML), without_marks(note.innerText));
}

/*
 * Tell which formats are active, to light up the buttons
 */
function on_selection() {
    if (document.activeElement !== note) {
        return;
    }
    var active = [];
    ['bold', 'italic', 'underline', 'insertUnorderedList', 'insertOrderedList'].forEach(function(command) {
        if (document.queryCommandState(command)) {
            active.push(command);
        }
    });
    var block = document.queryCommandValue('formatBlock');
    if (block === 'h2' || closest('h2')) {
        active.push('h2');
    }
    if (closest('blockquote')) {
        active.push('blockquote');
    }
    if (is_highlighted()) {
        active.push('highlight');
    }
    AelfEditor.onSelection(active.join(','));
}

function closest(selector) {
    var selection = window.getSelection();
    if (!selection.anchorNode) {
        return null;
    }
    var element = selection.anchorNode.nodeType === Node.ELEMENT_NODE ? selection.anchorNode : selection.anchorNode.parentElement;
    var found = element && element.closest(selector);
    return found && note.contains(found) ? found : null;
}

function is_highlighted() {
    var element = closest('[style*="background-color"]');
    return element !== null && element.style.backgroundColor !== 'transparent';
}

/*
 * Leave the highlighted text, to go on writing after it
 */
function stop_highlighting() {
    var highlighted = closest('[style*="background-color"]');
    var range = document.createRange();
    range.setStartAfter(highlighted);
    var outside = document.createTextNode(NOTHING);
    range.insertNode(outside);
    window.getSelection().collapse(outside, 1);
}

function format(command) {
    note.focus();
    if (command === 'h2') {
        document.execCommand('formatBlock', false, closest('h2') ? 'div' : 'h2');
    } else if (command === 'blockquote') {
        var quote = closest('blockquote');
        if (quote) {
            document.execCommand('formatBlock', false, 'div');
            // Some versions keep the quote around the text
            if (closest('blockquote')) {
                document.execCommand('outdent');
            }
        } else {
            document.execCommand('formatBlock', false, 'blockquote');
        }
    } else if (command === 'highlight') {
        if (window.getSelection().isCollapsed && is_highlighted()) {
            stop_highlighting();
            on_change();
            on_selection();
            return;
        }
        document.execCommand('styleWithCSS', false, true);
        document.execCommand('hiliteColor', false, is_highlighted() ? 'transparent' : HIGHLIGHT);
        document.execCommand('styleWithCSS', false, false);
    } else {
        document.execCommand(command);
    }
    on_change();
    on_selection();
}

function set_style(css) {
    document.getElementById('page-css').textContent = css;
}

function set_placeholder(text) {
    note.dataset.placeholder = text;
}

/*
 * Start writing at the end of the note
 */
function start_writing() {
    note.focus();
    var range = document.createRange();
    range.selectNodeContents(note);
    range.collapse(false);
    var selection = window.getSelection();
    selection.removeAllRanges();
    selection.addRange(range);
}

/*
 * Write what was dictated at the caret, separated from what is before it
 */
function insert_dictation(text) {
    if (document.activeElement !== note || !closest('#note')) {
        start_writing();
    }
    var selection = window.getSelection();
    var before = document.createRange();
    before.selectNodeContents(note);
    before.setEnd(selection.getRangeAt(0).startContainer, selection.getRangeAt(0).startOffset);
    var previous = without_marks(before.toString()).replace(/\u00a0/g, ' ');

    // Is there something before the caret in the same line ?
    var element = selection.anchorNode.nodeType === Node.ELEMENT_NODE ? selection.anchorNode : selection.anchorNode.parentElement;
    var line = element.closest('div, li, h2, blockquote, p');
    var is_line_start = previous === '';
    if (line && line !== note && note.contains(line)) {
        before.setStart(line, 0);
        is_line_start = without_marks(before.toString()).trim() === '';
    }

    if (is_line_start || /[.!?…]\s*$/.test(previous)) {
        text = text.charAt(0).toUpperCase() + text.slice(1);
    }
    if (!is_line_start && !/\s$/.test(previous) && !/^[\s,.;:!?…\u202f]/.test(text)) {
        text = ' ' + text;
    }
    text.split('\n').forEach(function(part, index) {
        if (index > 0) {
            document.execCommand('insertParagraph');
        }
        if (part) {
            document.execCommand('insertText', false, part);
        }
    });
    // Follow the text
    var caret = window.getSelection().getRangeAt(0).getBoundingClientRect();
    if (caret.bottom > window.innerHeight - 20) {
        window.scrollBy(0, caret.bottom - window.innerHeight + 60);
    }
    on_change();
}

// Only keep the text of what is pasted
note.addEventListener('paste', function(event) {
    event.preventDefault();
    document.execCommand('insertText', false, event.clipboardData.getData('text/plain'));
});
note.addEventListener('drop', function(event) {
    event.preventDefault();
});

// A new line after a title or a highlighted text is a normal text
note.addEventListener('keydown', function(event) {
    if (event.key !== 'Enter' || event.shiftKey) {
        return;
    }
    if (closest('h2') || is_highlighted()) {
        setTimeout(leave_formats, 0);
    }
});

function leave_formats() {
    if (closest('h2')) {
        document.execCommand('formatBlock', false, 'div');
    }
    // The new line is empty, unless a highlighted text was cut in two
    var highlighted = is_highlighted() && closest('[style*="background-color"]');
    if (highlighted && without_marks(highlighted.textContent) === '') {
        var line = document.createElement('br');
        highlighted.replaceWith(line);
        var range = document.createRange();
        range.setStartBefore(line);
        var selection = window.getSelection();
        selection.removeAllRanges();
        selection.addRange(range);
    }
    on_selection();
}

note.addEventListener('input', on_change);
document.addEventListener('selectionchange', on_selection);
note.classList.toggle('empty', is_empty());
