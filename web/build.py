#!/usr/bin/env python3
"""Dựng bản web của Tau vào web/dist từ web/app.html và app/src/main/assets (một nguồn trang duy nhất với Android). Một app web, hai kiểu hiển thị: điện thoại và máy tính.."""
import os, shutil, re
R = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
A = os.path.join(R, 'app/src/main/assets'); D = os.path.join(R, 'web/dist')
shutil.rmtree(D, ignore_errors=True); os.makedirs(D + '/pages')
for f in ('cuatoi.html', 'science.html', 'wellbeing.html'):
    shutil.copy(os.path.join(A, f), D + '/pages/' + f)
rd = lambda p: open(os.path.join(A, p), encoding='utf-8').read()
g = rd('games.html').replace('<script src="pet.js"></script>', '<script>' + rd('pet.js') + '</script>').replace('<script src="games2.js"></script>', '<script>' + rd('games2.js') + '</script>')
open(D + '/pages/games.html', 'w', encoding='utf-8').write(g)
h = open(os.path.join(R, 'web/app.html'), encoding='utf-8').read()
open(D + '/index.html', 'w', encoding='utf-8').write('<!doctype html><html lang="vi"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover">' + h + '</body></html>')
open(D + '/app-fragment.html', 'w', encoding='utf-8').write(h)
print('OK', os.listdir(D), os.listdir(D + '/pages'))
