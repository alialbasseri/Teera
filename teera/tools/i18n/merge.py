"""Join the translation batches (tools/i18n/batches/*.txt: id|English|Sorani|Badini, id = line of
keys.tsv) into tools/i18n/translations.tsv, keeping lines already there. Eastern Arabic digits in
the Kurdish become the game's own digits (0-9). python3 tools/i18n/merge.py
"""
import glob, os
HERE = os.path.dirname(os.path.abspath(__file__))
DIG = str.maketrans('٠١٢٣٤٥٦٧٨٩۰۱۲۳۴۵۶۷۸۹', '01234567890123456789')
keys = [l.rstrip('\n').split('\t')[0] for l in open(os.path.join(HERE, 'keys.tsv'), encoding='utf-8')]
rows = {}
tsv = os.path.join(HERE, 'translations.tsv')
order = []
if os.path.exists(tsv):
    for l in open(tsv, encoding='utf-8'):
        l = l.rstrip('\n')
        if not l or l.startswith('#'):
            continue
        c = (l.split('\t') + [''] * 4)[:4]
        rows[c[0]] = c[1:]; order.append(c[0])
for b in sorted(glob.glob(os.path.join(HERE, 'batches', '*.txt'))):
    for n, l in enumerate(open(b, encoding='utf-8'), 1):
        l = l.rstrip('\n')
        if not l.strip():
            continue
        parts = l.split('|')
        if len(parts) != 4:
            raise SystemExit(f'{os.path.basename(b)}:{n}: needs id|en|ckb|bdn, got {len(parts)} parts')
        i = int(parts[0]) - 1
        k = keys[i]
        vals = [p.replace('¦', '|') for p in (parts[1], parts[2].translate(DIG), parts[3].translate(DIG))]
        if not any(vals):
            continue
        # the {n} slots must match the Arabic's
        import re
        want = sorted(set(re.findall(r'\{\d+\}', k)))
        for v in vals:
            if v and sorted(set(re.findall(r'\{\d+\}', v.lstrip('?')))) != want:
                raise SystemExit(f'{os.path.basename(b)}:{n}: slots {want} differ in: {v}')
        if k not in rows:
            order.append(k)
        rows[k] = vals
with open(tsv, 'w', encoding='utf-8') as fh:
    fh.write('# Arabic (as in the code)\tEnglish\tKurdish Sorani\tKurdish Badini   (a cell starting with ? = to check with Ali)\n')
    for k in order:
        fh.write('\t'.join([k] + rows[k]) + '\n')
print(len(order), 'lines ->', tsv)
