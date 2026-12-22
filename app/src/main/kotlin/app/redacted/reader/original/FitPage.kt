package app.redacted.reader.original

/**
 * Nothing in the wiki's page is wider than the screen: some authors fix a box at a desktop width (51 of 1,477 pages,
 * up to 1000 px), which ran off a phone's edge. Pictures shrink with their box and keep their shape.
 */
internal const val FIT_CSS =
    "#page-content *{max-width:100%!important;box-sizing:border-box!important} #page-content img{height:auto!important} " +
        // A word longer than the screen breaks, as a fold's label joined by non-breaking spaces (6019).
        "#page-content{overflow-wrap:break-word} " +
        // The wiki's own bar for phones: its ≡ opens the wiki's menu, over the page.
        ".mobile-top-bar{display:none!important}"

/** Puts [FIT_CSS] into the page, once however often it runs. */
internal const val FIT_PAGE =
    "(function(){if(document.getElementById('redacted-fit'))return;var s=document.createElement('style');" +
        "s.id='redacted-fit';s.textContent='$FIT_CSS';document.documentElement.appendChild(s)})()"

/**
 * A box the fit narrowed to the screen loses the side margins it had beside its desktop width, so it fills its parent
 * and is not pushed past one edge (6019's records: 570 px wide, 40 px in from the left; 6484's floats). Only boxes as
 * wide as their parent allows, not placed apart from the page's flow. Again when a fold (of either kind) or tab opens:
 * what it hides has no width until then; and when the page turns, from the author's own margins.
 */
internal const val CENTRE_BOXES =
    "(function(){if(window.redactedCentre)return;window.redactedCentre=1;" +
        "function wide(e){var p=e.parentElement;if(!p||!e.offsetWidth)return false;var s=getComputedStyle(e);" +
        "if(s.position==='absolute'||s.position==='fixed'||s.display.indexOf('inline')===0)return false;" +
        "var q=getComputedStyle(p);var room=p.clientWidth-parseFloat(q.paddingLeft)-parseFloat(q.paddingRight);" +
        "return e.offsetWidth>=room-1&&(parseFloat(s.marginLeft)!==0||parseFloat(s.marginRight)!==0)}" +
        "var moved=[];function centre(){[].forEach.call(document.querySelectorAll('#page-content *'),function(e){if(wide(e)){" +
        "var st=e.style;moved.push([e,st.getPropertyValue('margin-left'),st.getPropertyPriority('margin-left')," +
        "st.getPropertyValue('margin-right'),st.getPropertyPriority('margin-right')]);" +
        "st.setProperty('margin-left','0','important');st.setProperty('margin-right','0','important')}})}" +
        // Turned, the page is laid out again at another width: the author's margins come back and are measured anew.
        "function again(){moved.splice(0).forEach(function(m){m[0].style.setProperty('margin-left',m[1],m[2]);" +
        "m[0].style.setProperty('margin-right',m[3],m[4])});centre()}var w=innerWidth;" +
        "addEventListener('resize',function(){if(innerWidth!==w){w=innerWidth;again()}});" +
        // Run while the page may still be loading its styles: measured again once they are in.
        "centre();if(document.readyState!=='complete')addEventListener('load',again);" +
        "document.addEventListener('click',function(ev){" +
        "if(ev.target.closest&&ev.target.closest('.collapsible-block-link,.yui-nav a,.colmod-link-top a'))setTimeout(again,0)})})()"

/**
 * Another wiki's page shows only the file. Those wikis keep the layout of their frame on servers the app never asks (it
 * loads nothing from outside the wiki's own), and without it their menus lie beside and over the text.
 */
internal const val OUTSIDE_CSS =
    "#header,#side-bar,#top-bar,#login-status,#page-options-container,#page-options-bottom,#footer{display:none!important} " +
        "#container-wrap,#container,#content-wrap,#main-content{position:static!important;float:none!important;width:auto!important;" +
        "min-width:0!important;max-width:none!important;margin:0!important} #main-content{padding:16px!important} " +
        // Its links stand without a space between them, so the row can't wrap and widens the whole page (SCP-ES-090: 605 px of 412).
        ".page-tags a{display:inline-block!important}"

/** Puts [OUTSIDE_CSS] into a page of Wikidot that isn't the English wiki's, once however often it runs. */
internal const val OUTSIDE_PAGE =
    "(function(){var h=location.hostname;if(!/\\.wikidot\\.com$/.test(h)||/(^|\\.)scp-wiki\\.wikidot\\.com$/.test(h)||" +
        "document.getElementById('redacted-outside'))return;var s=document.createElement('style');s.id='redacted-outside';" +
        "s.textContent='$OUTSIDE_CSS';document.documentElement.appendChild(s)})()"
