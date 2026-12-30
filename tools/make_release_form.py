"""Build a portable checklist from the same steps shipped in Arrow."""
import json
from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parent.parent
SCREENS = {'Folded', 'Unfolded', 'Both', 'N/A'}


def check(form):
    for key in ('version', 'label', 'title', 'summary', 'time'):
        assert isinstance(form[key], str) and form[key].strip(), key
    checks = [c for g in form['groups'] for c in g['checks']]
    assert checks and len(checks) == len({c['id'] for c in checks}), 'Every check needs its own number'
    assert all(g['name'].strip() and g['checks'] for g in form['groups'])
    for c in checks:
        assert c['title'] and c['expect'] and c['steps'] and all(c['steps']) and c['screen'] in SCREENS, c['id']


def page(form):
    template = (ROOT/'tools/release-form.template.html').read_text(encoding='utf-8')
    data = json.dumps(form, ensure_ascii=False).replace('<', r'\u003c').replace('\u2028', r'\u2028').replace('\u2029', r'\u2029')
    return template.replace('@@LABEL@@', form['label']).replace('@@FORM@@', data)


if __name__ == '__main__':
    form = json.loads((ROOT/'app/src/debug/assets/arrow-tests.json').read_text(encoding='utf-8'))
    gradle = (ROOT/'app/build.gradle').read_text()
    version = re.search(r'versionName\s+"([^"]+)"', gradle)[1]
    build = int(re.search(r'versionCode\s*=\s*(\d+)', gradle)[1])
    assert (form['version'], form['build']) == (version, build), 'Refresh the release checklist for this version'
    check(form)
    folder = Path(sys.argv[1] if len(sys.argv) > 1 else 'build')
    folder.mkdir(parents=True, exist_ok=True)
    out = folder/f'Arrow-{version}-test-form.html'
    out.write_text(page(form), encoding='utf-8')
    print(out)
