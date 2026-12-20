#!/usr/bin/env python3
"""Dựng bản web của Tau vào web/dist từ desktop/shell và app/src/main/assets (một nguồn trang duy nhất với Android)."""
import os, shutil, re
R = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
A = os.path.join(R, 'app/src/main/assets'); D = os.path.join(R, 'web/dist')
shutil.rmtree(D, ignore_errors=True); os.makedirs(D + '/pages')
for f in ('cuatoi.html', 'science.html', 'wellbeing.html'):
    shutil.copy(os.path.join(A, f), D + '/pages/' + f)
rd = lambda p: open(os.path.join(A, p), encoding='utf-8').read()
g = rd('games.html').replace('<script src="pet.js"></script>', '<script>' + rd('pet.js') + '</script>').replace('<script src="games2.js"></script>', '<script>' + rd('games2.js') + '</script>')
open(D + '/pages/games.html', 'w', encoding='utf-8').write(g)
h = open(os.path.join(R, 'desktop/shell/index.html'), encoding='utf-8').read()
h = h.replace("'tau://app/pages/'", "'pages/'").replace('<script>', '<script src="shim.js"></script><script>', 1)
h = h.replace('<title>Tau</title>', '<title>Tau</title><meta name="theme-color" content="#FAF5F0">')
open(D + '/index.html', 'w', encoding='utf-8').write(h)
shutil.copy(os.path.join(R, 'web/shim.js'), D + '/shim.js')
print('OK', os.listdir(D), os.listdir(D + '/pages'))
