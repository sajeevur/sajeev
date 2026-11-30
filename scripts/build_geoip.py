"""Convert the DB-IP Lite country CSV into a compact binary lookup table.

Format (big-endian): b'GEO1', u32 n4, u32 n6,
  n4 x (u32 ipv4_start, 2-byte country),  n6 x (u64 ipv6_top64_start, 2-byte country)
Each entry covers addresses up to the next entry's start; '--' means unknown.
"""
import csv, gzip, ipaddress, struct, sys

v4, v6 = [], []
with gzip.open(sys.argv[1], "rt") as f:
    for row in csv.reader(f):
        if len(row) < 3:
            continue
        a, b = ipaddress.ip_address(row[0]), ipaddress.ip_address(row[1])
        cc = (row[2] or "--")[:2].upper().ljust(2, "-")
        if a.version == 4:
            v4.append((int(a), int(b), cc))
        else:
            v6.append((int(a) >> 64, int(b) >> 64, cc))

def compact(rows):
    out, prev_end = [], -1
    def add(s, cc):
        if out and out[-1][1] == cc:
            return
        out.append((s, cc))
    for s, e, cc in sorted(rows):
        if e <= prev_end:
            continue
        if s <= prev_end:
            s = prev_end + 1
        elif s > prev_end + 1:
            add(prev_end + 1, "--")
        add(s, cc)
        prev_end = e
    return out

c4, c6 = compact(v4), compact(v6)
with open(sys.argv[2], "wb") as o:
    o.write(b"GEO1" + struct.pack(">II", len(c4), len(c6)))
    for s, cc in c4:
        o.write(struct.pack(">I", s) + cc.encode())
    for s, cc in c6:
        o.write(struct.pack(">Q", s) + cc.encode())
print(f"ipv4 ranges: {len(c4)}, ipv6 ranges: {len(c6)}")
