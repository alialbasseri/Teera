"""Make app/.../ui/Translations.kt from tools/i18n/translations.tsv.

translations.tsv: one line a text: Arabic key <tab> English <tab> Sorani <tab> Badini.
\\n, \\t and \\\\ stand for a new line, a tab and a backslash. An empty cell = not translated
(the Arabic shows). Lines starting with # are notes. A cell starting with ? is a line to
check with Ali: it is used, without the ?.

python3 tools/i18n/build.py
"""
import os

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.join(HERE, '..', '..')
SRC = os.path.join(HERE, 'translations.tsv')
OUT = os.path.join(ROOT, 'app/src/main/kotlin/com/teera/app/ui/Translations.kt')
LANGS = ['en', 'ckb', 'bdn']
SEP = '\u001e'  # between entries


def unescape(s):
    out, i = [], 0
    while i < len(s):
        if s[i] == '\\' and i + 1 < len(s):
            out.append({'n': '\n', 't': '\t', '\\': '\\'}.get(s[i + 1], s[i + 1])); i += 2
        else:
            out.append(s[i]); i += 1
    return ''.join(out)


def kotlin_literal(s):
    return '"' + s.replace('\\', '\\\\').replace('"', '\\"').replace('$', '\\$').replace('\n', '\\n') \
        .replace('\t', '\\t').replace('\r', '\\r').replace(SEP, '\\u001e') + '"'


def chunks(entries, limit=40000):
    """Join entries with SEP into literals of at most [limit] UTF-8 bytes (the JVM's cap is 65535)."""
    out, cur, size = [], [], 0
    for e in entries:
        b = len(e.encode('utf-8')) + 1
        if cur and size + b > limit:
            out.append(SEP.join(cur)); cur, size = [], 0
        cur.append(e); size += b
    out.append(SEP.join(cur))
    return out


def main():
    rows = []
    seen = set()
    for n, line in enumerate(open(SRC, encoding='utf-8'), 1):
        line = line.rstrip('\n')
        if not line or line.startswith('#'):
            continue
        cells = line.split('\t')
        key = unescape(cells[0])
        if key in seen:
            raise SystemExit(f'translations.tsv:{n}: the same Arabic twice: {key}')
        seen.add(key)
        vals = [unescape(c).lstrip('?') if c else '' for c in (cells[1:4] + [''] * 3)[:3]]
        if any(vals):
            rows.append((key, vals))
    keys = [k for k, _ in rows]
    body = ['// Made by tools/i18n/build.py from tools/i18n/translations.tsv: change the .tsv, not this file.',
            'package com.teera.app.ui', '',
            '/** The translations of the game\'s Arabic words, in the order of [keys]. */',
            'internal object Translations {',
            f'    private const val SEP = \'\\u001e\'',
            '    fun keys(): List<String> = split(KEYS)',
            '    fun values(code: String): List<String> = when (code) {']
    for lang in LANGS:
        body.append(f'        "{lang}" -> split({lang.upper()})')
    body.append('        else -> emptyList()')
    body.append('    }')
    body.append('    private fun split(parts: Array<String>): List<String> = parts.joinToString(SEP.toString()).split(SEP)')

    def arr(name, entries):
        body.append(f'    private val {name} = arrayOf(')
        for c in chunks(entries):
            body.append('        ' + kotlin_literal(c) + ',')
        body.append('    )')

    arr('KEYS', keys)
    for i, lang in enumerate(LANGS):
        arr(lang.upper(), [v[i] for _, v in rows])
    body.append('}')
    open(OUT, 'w', encoding='utf-8').write('\n'.join(body) + '\n')
    done = {lang: sum(1 for _, v in rows if v[i]) for i, lang in enumerate(LANGS)}
    print(len(keys), 'lines;', done, '->', os.path.relpath(OUT, ROOT))


if __name__ == '__main__':
    main()
