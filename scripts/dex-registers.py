"""Widest dex frames of one class, measured from dexdump -f output."""
import re
import sys

dump, wanted = sys.argv[1], sys.argv[2]
rows = []
klass = None
name = None
regs = ins = insns = None
for line in open(dump, errors="ignore"):
    m = re.search(r"Class descriptor\s*:\s*'L([^;]+);'", line)
    if m:
        klass = m.group(1)
        continue
    if klass is None or wanted not in klass:
        continue
    m = re.match(r"\s+name\s*:\s*'(.*)'", line)
    if m:
        name = m.group(1)
        regs = ins = insns = None
        continue
    m = re.match(r"\s+registers\s*:\s*(\d+)", line)
    if m:
        regs = int(m.group(1))
        continue
    m = re.match(r"\s+ins\s*:\s*(\d+)", line)
    if m:
        ins = int(m.group(1))
        continue
    m = re.match(r"\s+insns size\s*:\s*(\d+)", line)
    if m:
        insns = int(m.group(1))
        if name and regs is not None:
            rows.append((regs, ins or 0, insns or 0, klass.split("/")[-1] + "." + name))
        continue

if not rows:
    sys.exit("no methods measured for " + wanted)
rows.sort(reverse=True)
print("widest %d methods of %s:" % (min(len(rows), 10), wanted))
for regs, ins, insns, label in rows[:10]:
    print("  %4d registers  %4d in  %7d code units  %s" % (regs, ins, insns, label))
budget = 200
over = [r for r in rows if r[0] >= budget]
if over:
    print("OVER BUDGET (>= %d registers): %s" % (budget, over[0][3]))
    sys.exit(1)
print("every measured method is under %d registers" % budget)
