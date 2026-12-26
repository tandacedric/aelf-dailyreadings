/*
 * Return the whole text of the page, as displayed to the reader: title, reference, verse numbers
 * and content. If a title is provided, it replaces the title of the page.
 *
 * This works on a temporary, off-screen, copy of the page. The page itself, its selection and its
 * bookmarks are left untouched.
 */
function get_displayed_text(title) {
    var i;
    var container = document.createElement('div');
    container.style.position = 'absolute';
    container.style.left = '-10000px';
    container.innerHTML = document.body.innerHTML;

    // Remove what is not part of the text
    var ignored = container.querySelectorAll('script, .app-office-navigation, .next-page, .gospel-end' + (title ? ', .book-name' : ''));
    for (i = 0; i < ignored.length; i++) {
        ignored[i].parentNode.removeChild(ignored[i]);
    }

    // Verse numbers are floating blocks: put them back in the text flow
    var verses = container.querySelectorAll('.verse');
    for (i = 0; i < verses.length; i++) {
        verses[i].parentNode.replaceChild(document.createTextNode(verses[i].textContent + ' '), verses[i]);
    }

    // Override title
    var title_element = container.querySelector('h3');
    if (title && title_element) {
        title_element.textContent = title;
    }

    // "innerText" needs the element to be in the page to account for the line breaks
    document.documentElement.appendChild(container);
    var text = container.innerText;
    document.documentElement.removeChild(container);

    return text
        .replace(/[ \t]+\n/g, '\n')
        .replace(/\n{3,}/g, '\n\n')
        .trim();
}

/*
 * Return the selected text, without the verse numbers, along with the first and the last verses of
 * the selection, if any.
 */
function get_selected_passage() {
    var selection = window.getSelection();
    if (!selection || selection.rangeCount === 0 || selection.isCollapsed) {
        return null;
    }
    var i;
    var range = selection.getRangeAt(0);

    // Get the text
    var container = document.createElement('div');
    container.style.position = 'absolute';
    container.style.left = '-10000px';
    container.appendChild(range.cloneContents());
    var ignored = container.querySelectorAll('script, .verse, [aria-hidden="true"], .app-office-navigation, .next-page, .gospel-end');
    for (i = 0; i < ignored.length; i++) {
        ignored[i].parentNode.removeChild(ignored[i]);
    }
    document.documentElement.appendChild(container);
    var text = container.innerText;
    document.documentElement.removeChild(container);

    // Get the verses
    var first = 0;
    var last = 0;
    var lines = document.querySelectorAll('.line[id^="verse-"]');
    for (i = 0; i < lines.length; i++) {
        if (!range.intersectsNode(lines[i])) {
            continue;
        }

        // Ignore the verses which are only touched by the edges of the selection
        var selected = document.createRange();
        selected.selectNodeContents(lines[i]);
        if (range.compareBoundaryPoints(Range.START_TO_START, selected) > 0) {
            selected.setStart(range.startContainer, range.startOffset);
        }
        if (range.compareBoundaryPoints(Range.END_TO_END, selected) < 0) {
            selected.setEnd(range.endContainer, range.endOffset);
        }
        if (!selected.toString().replace(/^[0-9]+[a-z]?/, '').trim()) {
            continue;
        }

        var verse = parseInt(lines[i].id.split('-')[1]);
        if (!isNaN(verse)) {
            first = first || verse;
            last = verse;
        }
    }

    return {
        text: text.replace(/[ \t]+\n/g, '\n').replace(/\n{3,}/g, '\n\n').trim(),
        first: first,
        last: last
    };
}
