"""List every Arabic text the player can see, as keys for the translations.

Reads the Kotlin string literals that hold Arabic in the shared game code (app, core,
desktop, web, and the server files whose words reach the player's screen). A literal
with templates ($name, ${expr}) becomes a pattern key: each template is {0}, {1}, ...
Writes tools/i18n/keys.tsv: key <tab> where (first file:line) <tab> count.

python3 tools/i18n/extract.py
"""
import os
import re
import sys
from collections import OrderedDict

ROOT = os.path.join(os.path.dirname(__file__), '..', '..')
SCOPE = [
    'app/src/main/kotlin', 'core/src/main/kotlin', 'desktop/src/main/kotlin', 'web/src/wasmJsMain/kotlin',
]
# server files whose words are shown on the player's screen (notices, cups, wallet)
ROOM_FILES = ['GameServer.kt', 'Wallet.kt', 'WeeklyCup.kt', 'Progress.kt', 'Matchmaker.kt', 'Tournaments.kt',
              'Records.kt', 'NameBook.kt', 'Accounts.kt', 'RoomRegistry.kt', 'Insights.kt', 'SoloRuns.kt',
              'RealPlayers.kt', 'Identities.kt', 'Notify.kt']
# the server's own reminders (sent in each player's language, review item 24)
SERVER_FILES = ['server/src/main/kotlin/com/teera/server/Reminders.kt']
# files that only the admin or the server reads
SKIP = re.compile(r'(Translations\.kt|Lang\.kt|Admin|Analytics|TextIdeas|TextLists|Seo|Landing|Xlsx|Push\.kt)')
AR = re.compile(r'[\u0600-\u06FF]')


def literals(src):
    """Yield (offset, parts) for each string literal; parts are str or ('T', expr)."""
    i, n = 0, len(src)
    while i < n:
        c = src[i]
        if src.startswith('//', i):
            j = src.find('\n', i); i = n if j < 0 else j; continue
        if src.startswith('/*', i):
            j = src.find('*/', i + 2); i = n if j < 0 else j + 2; continue
        if c == "'":
            # char literal
            j = i + 1
            while j < n and src[j] != "'":
                j += 2 if src[j] == '\\' else 1
            i = j + 1; continue
        if c == '"':
            raw = src.startswith('"""', i)
            start = i
            i += 3 if raw else 1
            parts, buf = [], []
            while i < n:
                if raw and src.startswith('"""', i):
                    while i + 3 < n and src[i + 3] == '"':
                        buf.append('"'); i += 1
                    i += 3; break
                if not raw and src[i] == '"':
                    i += 1; break
                if not raw and src[i] == '\\':
                    esc = src[i + 1]
                    if esc == 'u':
                        buf.append(chr(int(src[i + 2:i + 6], 16))); i += 6
                    else:
                        buf.append({'n': '\n', 't': '\t', '"': '"', '\\': '\\', '$': '$', "'": "'", 'r': '\r'}.get(esc, esc)); i += 2
                    continue
                if src[i] == '$' and i + 1 < n and src[i + 1] == '{':
                    depth, j = 1, i + 2
                    while j < n and depth:
                        if src[j] == '{': depth += 1
                        elif src[j] == '}': depth -= 1
                        elif src[j] == '"':
                            # nested string inside the template: skip it
                            k = j + 1
                            while k < n and src[k] != '"':
                                k += 2 if src[k] == '\\' else 1
                            j = k
                        j += 1
                    if buf: parts.append(''.join(buf)); buf = []
                    parts.append(('T', src[i + 2:j - 1])); i = j; continue
                if src[i] == '$' and i + 1 < n and (src[i + 1].isalpha() or src[i + 1] == '_'):
                    j = i + 1
                    while j < n and (src[j].isalnum() or src[j] == '_'):
                        j += 1
                    if buf: parts.append(''.join(buf)); buf = []
                    parts.append(('T', src[i + 1:j])); i = j; continue
                buf.append(src[i]); i += 1
            if buf: parts.append(''.join(buf))
            yield start, parts
            continue
        i += 1


def key_of(parts):
    out, k = [], 0
    for p in parts:
        if isinstance(p, tuple):
            out.append('{%d}' % k); k += 1
        else:
            # {name}, {n} ... in the notifications' words are filled in later: slots too
            for i, bit in enumerate(re.split(r'(\{[a-z]+\})', p)):
                if i % 2:
                    out.append('{%d}' % k); k += 1
                else:
                    out.append(bit.replace('{', '{{').replace('}', '}}'))
    return ''.join(out)


def files():
    for d in SCOPE:
        for root, _, fs in os.walk(os.path.join(ROOT, d)):
            for f in fs:
                if f.endswith('.kt') and not SKIP.search(f):
                    yield os.path.join(root, f)
    for f in ROOM_FILES:
        p = os.path.join(ROOT, 'room/src/main/kotlin/com/teera/room', f)
        if os.path.exists(p):
            yield p
    for f in SERVER_FILES:
        yield os.path.join(ROOT, f)


def main():
    keys = OrderedDict()
    for path in sorted(files()):
        src = open(path, encoding='utf-8').read()
        rel = os.path.relpath(path, ROOT)
        for off, parts in literals(src):
            text = ''.join(p for p in parts if not isinstance(p, tuple))
            if not AR.search(text):
                continue
            line = src.count('\n', 0, off) + 1
            k = key_of(parts)
            if k not in keys:
                keys[k] = [f'{rel}:{line}', 0]
            keys[k][1] += 1
    out = os.path.join(os.path.dirname(__file__), 'keys.tsv')
    # Keep the order already there (the batches name keys by their line), new keys at the end.
    if os.path.exists(out):
        old = OrderedDict()
        for line in open(out, encoding='utf-8'):
            c = line.rstrip('\n').split('\t')
            k = c[0].replace('\\n', '\n').replace('\\t', '\t').replace('\\\\', '\\')
            old[k] = keys.get(k, [c[1] if len(c) > 1 else '', 0])
        for k, v in keys.items():
            if k not in old:
                old[k] = v
        keys = old
    with open(out, 'w', encoding='utf-8') as fh:
        for k, (where, c) in keys.items():
            fh.write(k.replace('\\', '\\\\').replace('\n', '\\n').replace('\t', '\\t') + '\t' + where + '\t' + str(c) + '\n')
    print(len(keys), 'keys ->', out, file=sys.stderr)


if __name__ == '__main__':
    main()
