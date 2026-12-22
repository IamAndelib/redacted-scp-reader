package app.redacted.reader.original

/**
 * Whatever a page of the wiki holds, it is never wider than the screen: [FIT_CSS] knows the usual causes, this finds the
 * rest by measuring. Only a page that is too wide is touched, in steps, each only when the one before wasn't enough:
 *
 * 1. Text that isn't allowed to wrap wraps, and what is wider than its place shrinks.
 * 2. A box that would fit but stands over the edge moves in.
 * 3. A box that can't fit slides sideways by itself, so nothing in it is lost.
 * 4. What lies wholly beyond the edge (a menu waiting there) no longer widens the page.
 *
 * It looks again whenever the page grows or shrinks (a fold opens, a picture arrives) and after a tap, and starts over from the author's
 * own styles when the screen turns.
 */
internal const val KEEP_IN =
    "(function(){if(window.redactedKeepIn)return;window.redactedKeepIn=1;var root=document.documentElement,done=[],queued=false;" +
        "function set(e,name,value){done.push([e,name,e.style.getPropertyValue(name),e.style.getPropertyPriority(name)]);" +
        "e.style.setProperty(name,value,'important')}" +
        "function wide(){return root.scrollWidth>root.clientWidth+1}" +
        // Inside something that slides or cuts off by itself, it doesn't widen the page.
        "function held(e){for(var a=e.parentElement;a&&a!==document.body;a=a.parentElement)" +
        "if(getComputedStyle(a).overflowX!=='visible')return true;return false}" +
        "function box(e){var r=e.getBoundingClientRect();return{left:r.left+pageXOffset,right:r.right+pageXOffset,width:r.width}}" +
        "function out(b){return b.width&&b.right>root.clientWidth+1&&b.left<root.clientWidth}" +
        // A line can run out of a box that itself fits.
        "function runs(e){return[].some.call(e.childNodes,function(t){if(t.nodeType!==3||!t.data.trim())return false;" +
        "var line=document.createRange();line.selectNodeContents(t);return out(box(line))})}" +
        "function over(){return[].filter.call(document.body.querySelectorAll('*'),function(e){return(out(box(e))||runs(e))&&!held(e)})}" +
        "function inline(e){return getComputedStyle(e).display==='inline'}" +
        // One of a row (a cell, a card beside others): moved by itself it would cover the one before it.
        "function inRow(e){return/^(table-|inline)/.test(getComputedStyle(e).display)||" +
        "/flex|grid/.test(getComputedStyle(e.parentElement).display)}" +
        "function wrap(e){var space=getComputedStyle(e).whiteSpace;if(space==='nowrap')set(e,'white-space','normal');" +
        "if(space==='pre')set(e,'white-space','pre-wrap');" +
        // In a table a word that may break anywhere makes its column one letter wide.
        "set(e,'overflow-wrap','break-word');if(!e.closest('table'))set(e,'word-break','break-word');" +
        "set(e,'min-width','0');set(e,'max-width','100%');" +
        "set(e,'box-sizing','border-box')}" +
        "function move(e){var b=box(e),by=Math.min(b.right-root.clientWidth,b.left);" +
        "if(!inRow(e)&&b.width<=root.clientWidth&&by>0)" +
        "set(e,'margin-left',(parseFloat(getComputedStyle(e).marginLeft)||0)-Math.ceil(by)+'px')}" +
        "function slide(e){while(inRow(e)&&e.parentElement!==document.body)e=e.parentElement;var b=box(e);if(held(e))return;" +
        "if(e.tagName==='TABLE')set(e,'display','block');set(e,'min-width','0');set(e,'overflow-x','auto');" +
        "if(out(b))set(e,'max-width',Math.floor(root.clientWidth-Math.max(b.left,0))+'px')}" +
        "var ends=[];function cut(){var from=done.length;set(root,'overflow-x','hidden');set(document.body,'position','relative');" +
        "set(document.body,'overflow-x',CSS.supports('overflow-x','clip')?'clip':'hidden');ends=done.splice(from)}" +
        "function undo(list){list.splice(0).reverse().forEach(function(d){d[0].style.setProperty(d[1],d[2],d[3])})}" +
        // Cut off, the page would no longer say that something new is too wide.
        "function keep(){queued=false;undo(ends);if(wide())over().forEach(wrap);if(wide())over().forEach(move);" +
        "if(wide())over().forEach(slide);if(wide())cut()}" +
        "function soon(){if(!queued){queued=true;requestAnimationFrame(keep)}}" +
        "var width=root.clientWidth;addEventListener('resize',function(){if(root.clientWidth===width)return;width=root.clientWidth;" +
        "undo(ends);undo(done);soon()});" +
        // Another tab can be as high as the one before it.
        "document.addEventListener('click',function(){soon();setTimeout(soon,300)},true);" +
        "addEventListener('load',soon);new ResizeObserver(soon).observe(document.body);keep()})()"
