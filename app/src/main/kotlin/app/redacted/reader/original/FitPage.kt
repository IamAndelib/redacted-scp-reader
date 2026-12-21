package app.redacted.reader.original

/**
 * Nothing in the wiki's page is wider than the screen: some authors fix a box at a desktop width (51 of 1,477 pages,
 * up to 1000 px), which ran off a phone's edge. Pictures shrink with their box and keep their shape.
 */
internal const val FIT_CSS =
    "#page-content *{max-width:100%!important;box-sizing:border-box!important} #page-content img{height:auto!important}"

/** Puts [FIT_CSS] into the page, once however often it runs. */
internal const val FIT_PAGE =
    "(function(){if(document.getElementById('redacted-fit'))return;var s=document.createElement('style');" +
        "s.id='redacted-fit';s.textContent='$FIT_CSS';document.documentElement.appendChild(s)})()"
