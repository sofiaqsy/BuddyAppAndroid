"""Convert Buddy's iOS icon SVGs (path, circle, rect on a 24x24 grid) to Android VectorDrawables.
usage (from BuddyAppAndroid): python3 -I tools/svg2vd.py ../buddyapp/BuddyApp/Resources/Assets.xcassets/BuddyIcons app/src/main/res/drawable"""
import os, re, sys, xml.etree.ElementTree as ET
src, dst = sys.argv[1], sys.argv[2]
NS = '{http://www.w3.org/2000/svg}'

NUM = re.compile(r'\s*,?\s*([-+]?(?:\d*\.\d+|\d+\.?)(?:[eE][-+]?\d+)?)')
FLAG = re.compile(r'\s*,?\s*([01])')
def normalize(d):
    """Rewrite SVG path data with explicit separators; arc flags may be packed ('0114 0')."""
    out, i, cmd = [], 0, None
    counts = {'m':2,'l':2,'h':1,'v':1,'c':6,'s':4,'q':4,'t':2,'a':7,'z':0}
    while i < len(d):
        ch = d[i]
        if ch.isspace() or ch == ',': i += 1; continue
        if ch.isalpha():
            cmd = ch; out.append(ch); i += 1
            if ch in 'zZ': continue
        n = counts[cmd.lower()]
        vals = []
        for k in range(n):
            rx = FLAG if (cmd in 'aA' and k in (3, 4)) else NUM
            m = rx.match(d, i)
            if not m: raise SystemExit(f'bad path near {d[i:i+12]!r}')
            vals.append(m.group(1)); i = m.end()
        out.append(' '.join(vals))
        if cmd == 'm': cmd = 'l'
        elif cmd == 'M': cmd = 'L'
    return ' '.join(out)

def snake(s): return re.sub(r'([A-Z])', lambda m: '_' + m.group(1).lower(), s)
def f(v): return ('%.4f' % v).rstrip('0').rstrip('.')
def circle(e):
    cx, cy, r = (float(e.get(k)) for k in ('cx', 'cy', 'r'))
    return f"M{f(cx-r)},{f(cy)}a{f(r)},{f(r)} 0 1,0 {f(2*r)},0a{f(r)},{f(r)} 0 1,0 {f(-2*r)},0z"
def rect(e):
    x, y, w, h = (float(e.get(k)) for k in ('x', 'y', 'width', 'height'))
    r = min(float(e.get('rx', 0)), w / 2, h / 2)
    if r == 0: return f"M{f(x)},{f(y)}h{f(w)}v{f(h)}h{f(-w)}z"
    return (f"M{f(x+r)},{f(y)}H{f(x+w-r)}A{f(r)},{f(r)} 0 0,1 {f(x+w)},{f(y+r)}V{f(y+h-r)}"
            f"A{f(r)},{f(r)} 0 0,1 {f(x+w-r)},{f(y+h)}H{f(x+r)}A{f(r)},{f(r)} 0 0,1 {f(x)},{f(y+h-r)}"
            f"V{f(y+r)}A{f(r)},{f(r)} 0 0,1 {f(x+r)},{f(y)}z")
done = 0
for d in sorted(os.listdir(src)):
    if not d.endswith('.imageset'): continue
    name = d[:-len('.imageset')]                      # bi.comoLlegar.line
    svg = [x for x in os.listdir(os.path.join(src, d)) if x.endswith('.svg')][0]
    root = ET.parse(os.path.join(src, d, svg)).getroot()
    assert root.get('viewBox') == '0 0 24 24', (name, root.get('viewBox'))
    paths = []
    for e in root.iter():
        tag = e.tag.replace(NS, '')
        if tag == 'svg': continue
        if tag == 'path': data = e.get('d')
        elif tag == 'circle': data = circle(e)
        elif tag == 'rect': data = rect(e)
        else: raise SystemExit(f'unsupported <{tag}> in {name}')
        attrs = [f'android:pathData="{normalize(data)}"']
        fill = e.get('fill', '#000')
        if fill != 'none': attrs.append('android:fillColor="#FF000000"')
        if e.get('stroke'):
            attrs += ['android:strokeColor="#FF000000"', f'android:strokeWidth="{e.get("stroke-width", "1")}"']
            if e.get('stroke-linecap'): attrs.append(f'android:strokeLineCap="{e.get("stroke-linecap")}"')
            if e.get('stroke-linejoin'): attrs.append(f'android:strokeLineJoin="{e.get("stroke-linejoin")}"')
        paths.append('    <path\n        ' + '\n        '.join(attrs) + ' />')
    _, icon, layer = name.split('.')
    out = os.path.join(dst, f'bi_{snake(icon)}_{layer}.xml')
    with open(out, 'w') as fh:
        fh.write('<?xml version="1.0" encoding="utf-8"?>\n'
                 f'<!-- Buddy icon {icon} ({layer}), converted from iOS Assets.xcassets/BuddyIcons/{d}. Do not edit by hand. -->\n'
                 '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
                 '    android:width="24dp" android:height="24dp"\n'
                 '    android:viewportWidth="24" android:viewportHeight="24">\n' + '\n'.join(paths) + '\n</vector>\n')
    done += 1
print('converted', done)
