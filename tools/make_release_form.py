"""Build a portable checklist from the same steps shipped in Arrow."""
import json
from pathlib import Path
import re
import sys

root = Path(__file__).resolve().parent.parent
form = json.loads((root/'app/src/debug/assets/arrow-tests.json').read_text(encoding='utf-8'))
version = re.search(r'versionName\s+"([^"]+)"', (root/'app/build.gradle').read_text())[1]
assert form['version'] == version, 'Refresh the release checklist for this version'
assert len(form['checks']) == len({c['id'] for c in form['checks']}) > 0
for c in form['checks']:
    assert c['title'] and c['expect'] and c['steps'] and all(c['steps'])
folder = Path(sys.argv[1] if len(sys.argv) > 1 else 'build')
folder.mkdir(parents=True, exist_ok=True)
template = (root/'tools/release-form.template.html').read_text(encoding='utf-8')
out = folder/f'Arrow-{version}-test-form.html'
data = json.dumps(form, ensure_ascii=False).replace('<', r'\u003c')
out.write_text(template.replace('@@FORM@@', data).replace('@@VERSION@@', version), encoding='utf-8')
print(out)
