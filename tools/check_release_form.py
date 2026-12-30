"""Use the offline form in a real browser. Needs Playwright for Python and Chromium.

Usage: check_release_form.py FORM [SCREENSHOT-FOLDER]   (CHROME names another browser binary)
"""
import json
import os
from pathlib import Path
import sys
import tempfile

from playwright.sync_api import sync_playwright

sys.path.insert(0, str(Path(__file__).resolve().parent))
from make_release_form import check, page as build  # noqa: E402

# Any attempt to read the clipboard counts as a failure.
WATCH = """window.reads=0;if(navigator.clipboard){for(const k of ['read','readText'])
Object.defineProperty(navigator.clipboard,k,{value:()=>{window.reads++;return Promise.reject(Error('read'))}})}
document.addEventListener('paste',()=>window.reads++,true);"""
MISSING = "Object.defineProperty(Navigator.prototype,'clipboard',{get:()=>undefined});"
BLOCKED_ACCESS = "Object.defineProperty(Navigator.prototype,'clipboard',{get:()=>{throw new DOMException('blocked','SecurityError')}});"
DENIED = "Clipboard.prototype.writeText=()=>Promise.reject(new DOMException('no','NotAllowedError'));"
SILENT = "Clipboard.prototype.writeText=()=>new Promise(()=>{});"
NO_COMMAND = "Document.prototype.execCommand=()=>false;"
NO_STORAGE = "Object.defineProperty(window,'localStorage',{get:()=>{throw new DOMException('no','SecurityError')}});"


# Which keys the page changes, and a storage that answers nothing.
WRITES = """window.writes=[];for(const k of ['setItem','removeItem','clear']){const real=Storage.prototype[k];
Storage.prototype[k]=function(...a){window.writes.push(a[0]);return real.apply(this,a)}}"""
EMPTY = "Storage.prototype.getItem=()=>null;"


def main():
    form = Path(sys.argv[1]).resolve()
    shots = Path(sys.argv[2]) if len(sys.argv) > 2 else None
    example = json.loads((Path(__file__).parent/'release-form.example.json').read_text(encoding='utf-8'))
    check(example['form'])
    with sync_playwright() as play, tempfile.TemporaryDirectory() as folder:
        browser = play.chromium.launch(executable_path=os.environ.get('CHROME'))

        def phone(*scripts, width=412, height=915, scale=1, url=form.as_uri()):
            """A touch phone that opened the saved file. Nothing may go online."""
            context = browser.new_context(viewport={'width': width, 'height': height}, is_mobile=True, has_touch=True,
                                          device_scale_factor=2)
            context.route('http*://**', lambda route: sys.exit('The form went online'))
            for script in (WATCH, *scripts):
                context.add_init_script(script)
            tab = context.new_page()
            tab.goto(url)
            if scale != 1:
                tab.add_style_tag(content=f'html{{font-size:{16*scale}px}}')
            return tab

        def pasted(tab):
            """Paste into an empty note, as the tester would."""
            note = tab.context.new_page()
            note.set_content('<textarea autofocus></textarea>')
            note.focus('textarea')
            note.keyboard.press('Control+V')
            text = note.input_value('textarea')
            note.close()
            tab.bring_to_front()
            return text

        def message(tab, part):
            tab.wait_for_function('p=>document.getElementById("message").textContent.includes(p)', arg=part)

        # One tap copies, by whichever way the browser allows. An edit clears the message and the next tap has it.
        for name, scripts in {'Clipboard API': (), 'no Clipboard API': (MISSING,), 'denied': (DENIED,), 'blocked access': (BLOCKED_ACCESS,), 'no answer': (SILENT,)}.items():
            tab = phone(*scripts)
            head = tab.evaluate('build')
            tab.tap('#check-01 button:has-text("Pass")')
            tab.tap('#copy')
            message(tab, head + ' copied')
            first = pasted(tab)
            assert first == tab.input_value('#report') and first.startswith('Arrow ' + tab.evaluate('form.label') + ' results\n'), name
            tab.fill('#notes-02', 'Latest <edit> “here”')
            assert tab.inner_text('#message') == '', name
            tab.tap('#copy')
            message(tab, head + ' copied')
            second = pasted(tab)
            assert 'Latest <edit> “here”' in second and second == tab.input_value('#report') != first, name
            assert tab.evaluate('getSelection().toString()') == '' and not tab.is_visible('#save'), name
            assert tab.evaluate('window.reads') == 0, name
            tab.context.close()

        # When nothing works the report is selected, a file is offered, and an edit takes both back.
        tab = phone(DENIED, NO_COMMAND)
        tab.tap('#copy')
        message(tab, 'blocked copying')
        assert tab.evaluate('(a=>a===document.activeElement&&a.selectionStart===0&&a.selectionEnd===a.value.length)(document.getElementById("report"))')
        with tab.expect_download() as download:
            tab.tap('#save')
        assert Path(download.value.path()).read_text(encoding='utf-8') == tab.input_value('#report')
        tab.select_option('#screen-03', 'Folded')
        assert tab.inner_text('#message') == '' and not tab.is_visible('#save')
        tab.context.close()

        # An edit made while the browser is still deciding is never reported as copied.
        tab = phone(SILENT, "window.fallbacks=0;document.addEventListener('copy',()=>window.fallbacks++);")
        tab.tap('#copy')
        tab.fill('#observations', 'Typed late')
        message(tab, 'Tap Copy again')
        assert tab.evaluate('window.fallbacks') == 0, 'Fallback copied stale answers'
        tab.context.close()

        # Progress survives a reload, clears only on request and leaves other builds alone.
        tab = phone(WRITES)
        tab.tap('#check-02 button:has-text("Issue")')
        tab.select_option('#screen-02', 'Folded')
        tab.fill('#notes-02', 'Kept')
        tab.fill('#device', 'Test phone')
        before = tab.input_value('#report')
        for _ in range(40):  # Chromium sometimes returns empty storage right after a reload.
            tab.reload()
            assert tab.input_value('#report') == before and 'Kept' in before and '1 issue' in before
            assert tab.evaluate('window.writes') == [], 'Opening the form wrote something'
        tab.once('dialog', lambda d: d.dismiss())
        tab.tap('#reset')
        assert tab.input_value('#report') == before
        tab.once('dialog', lambda d: d.accept())
        tab.tap('#reset')
        assert 'Kept' not in tab.input_value('#report') and '0 passed · 0 issues · 0 skipped' in tab.input_value('#report')
        # Only this build's report is ever touched.
        assert set(tab.evaluate('window.writes')) == {tab.evaluate('key')}
        tab.evaluate("localStorage.setItem(key,'{\"items\":[1]}')")
        tab.evaluate("history.replaceState({[key]:'broken'},'')")
        tab.reload()
        assert '0 passed' in tab.input_value('#report')
        # A second tap on an answer takes it back.
        for expected in ('1 passed', '0 passed'):
            tab.tap('#check-01 button:has-text("Pass")')
            assert expected in tab.inner_text('#counts')
        tab.context.close()

        # Storage that comes back empty neither loses the report nor gets a blank one written over it.
        tab = phone(WRITES, EMPTY)
        tab.fill('#notes-02', 'Still here')
        tab.reload()
        assert 'Still here' in tab.input_value('#report') and tab.evaluate('window.writes') == []
        tab.context.close()

        # A file viewer can give the page no storage and no Clipboard API at all.
        tab = phone(NO_STORAGE, MISSING)
        assert 'can’t save' in tab.inner_text('#storage')
        tab.tap('#copy')
        message(tab, 'copied')
        assert pasted(tab) == tab.input_value('#report')
        tab.context.close()

        # Sizes from a small phone to the inner screen, larger text and a short landscape window.
        for width, height, scale in ((320, 640, 1), (412, 915, 1), (412, 915, 2), (640, 320, 1), (820, 380, 1.5), (840, 757, 1)):
            tab = phone(width=width, height=height, scale=scale)
            label = f'{width}x{height} text {scale}'
            assert tab.evaluate('document.documentElement.scrollWidth') <= width, label
            small = tab.evaluate('[...document.querySelectorAll("button,select")].filter(b=>b.offsetParent&&b.offsetHeight<44).map(b=>b.id)')
            assert not small, (label, small)
            if shots:
                shots.mkdir(parents=True, exist_ok=True)
                tab.screenshot(path=shots/f'form-{width}x{height}-{scale}.png')
            tab.locator('#notes-01').scroll_into_view_if_needed()
            tab.fill('#notes-01', 'Reachable')
            tab.tap('#copy')
            message(tab, 'copied')
            assert 'Reachable' in pasted(tab), label
            tab.context.close()

        # The same answers give the same report as the app. ArrowTestReportTest reads this example too.
        sample = Path(folder)/'example.html'
        sample.write_text(build(example['form']), encoding='utf-8')
        tab = phone(url=sample.as_uri())
        tab.evaluate('a=>{state={...fresh(),...a};draw()}', example['answers'])
        assert tab.input_value('#report') == example['report']
        tab.context.close()
        browser.close()
    print('Form passed', form.name)


if __name__ == '__main__':
    main()
