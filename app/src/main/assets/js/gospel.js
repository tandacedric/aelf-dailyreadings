/*
 * End of the Gospel: the application asks whether the reader came down to it.
 */
function is_gospel_end_visible() {
    var end = document.getElementById('gospel-end');
    return !!end && end.getBoundingClientRect().top < window.innerHeight;
}

function set_gospel_read(is_read) {
    var button = document.getElementById('gospel-read');
    if (button) {
        button.textContent = is_read ? 'Évangile lu' : 'J’ai lu';
        button.className = is_read ? 'done' : '';
    }
}
