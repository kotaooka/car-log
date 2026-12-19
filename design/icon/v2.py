import sys
S=sys.argv[1]
roads='M-6 40 38 18 70 -6M-6 70 24 56 50 -6M66 114 84 78 114 60M44 114 70 92 114 84M84 78 60 60M24 56 46 74'
route='M8 110C32 98 26 74 54 54'
bg=f'<defs><linearGradient id="b" x1="18" y1="18" x2="90" y2="90" gradientUnits="userSpaceOnUse"><stop offset="0" stop-color="#3A80FF"/><stop offset="1" stop-color="#0B2F90"/></linearGradient></defs><path d="M0 0h108v108H0z" fill="url(#b)"/><path d="{roads}" fill="none" stroke="#fff" stroke-opacity=".12" stroke-width="3"/>'
fg=f'<defs><filter id="s" x="-60%" y="-60%" width="220%" height="220%"><feGaussianBlur stdDeviation="2.4"/></filter></defs><path d="{route}" fill="none" stroke="#A9CBFF" stroke-width="7.5" stroke-linecap="round"/><rect x="46" y="33" width="18" height="40" rx="7" fill="#03123A" opacity=".6" filter="url(#s)" transform="rotate(45 55 53) translate(2 2)"/><image href="w-top.webp" x="22.500" y="20.500" width="65" height="65" transform="rotate(45 55 53)"/>'
car='M-6.500 -27.500C-2 -28.500 2 -28.500 6.500 -27.500C10 -26.500 11.500 -23 11.500 -18L11 -8.500 14.800 -6.500V-4L11 -4.500V6L12 14V22C12 26 10 27.500 7 28H-7C-10 27.500 -12 26 -12 22V14L-11 6V-4.500L-14.800 -4V-6.500L-11 -8.500 -11.500 -18C-11.500 -23 -10 -26.500 -6.500 -27.500ZM-8.800 -9C-3 -12 3 -12 8.800 -9L6.500 -1C3 -2 -3 -2 -6.500 -1ZM-6 14H6L7.500 21.500H-7.500ZM-9 -4 -7.400 1.500V12L-9 8ZM9 -4 7.400 1.500V12L9 8Z'
mono=lambda i:f'<path d="M12 103C24 97 25 88 32.500 77.500" fill="none" stroke="{i}" stroke-width="6" stroke-linecap="round"/><path d="{car}" fill="{i}" fill-rule="evenodd" transform="translate(56 52) rotate(45)"/>'
svg=lambda b,v='0 0 108 108':f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{v}">{b}</svg>'
open(S+'/icon/fg.html','w').write(f'<style>body{{margin:0}}svg{{display:block;width:432px}}</style>{svg(fg)}')
v='18 18 72 72'
h='<!doctype html><meta charset=utf-8><style>body{margin:0}.r{display:flex;gap:30px;padding:20px;align-items:center}.i{overflow:hidden;flex:none}svg{display:block;width:100%;height:100%}</style>'
for c,t,ink in(('#dfe5ea','#c9d7f5','#1b3a7a'),('#141c26','#26354f','#c9dcff')):
    h+=f'<div class=r style="background:{c}">'
    for s,r in((192,50),(192,26),(96,50),(48,50),(48,26),(24,50)): h+=f'<div class=i style="width:{s}px;height:{s}px;border-radius:{r}%">{svg(bg+fg,v)}</div>'
    for s in(96,48,24): h+=f'<div class=i style="width:{s}px;height:{s}px;border-radius:50%;background:{t}">{svg(mono(ink),v)}</div>'
    h+='</div>'
open(S+'/icon/final.html','w').write(h)
R='app/src/main/res/'; X='<?xml version="1.0" encoding="utf-8"?>\n'; V='<vector xmlns:android="http://schemas.android.com/apk/res/android"'+'%s android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">\n'
open(R+'drawable/ic_launcher_background.xml','w',newline='\n').write(X+V%' xmlns:aapt="http://schemas.android.com/aapt"'+f'''    <path android:pathData="M0 0h108v108H0z">
        <aapt:attr name="android:fillColor">
            <gradient android:type="linear" android:startX="18" android:startY="18" android:endX="90" android:endY="90" android:startColor="#FF3A80FF" android:endColor="#FF0B2F90" />
        </aapt:attr>
    </path>
    <path android:pathData="{roads}" android:strokeColor="#1FFFFFFF" android:strokeWidth="3" android:fillColor="#00000000" />
</vector>
''')
open(R+'drawable/ic_launcher_monochrome.xml','w',newline='\n').write(X+V%''+f'''    <path android:pathData="M12 103C24 97 25 88 32.500 77.500" android:strokeColor="#FF000000" android:strokeWidth="6" android:strokeLineCap="round" android:fillColor="#00000000" />
    <group android:translateX="56" android:translateY="52" android:rotation="45">
        <path android:pathData="{car}" android:fillColor="#FF000000" android:fillType="evenOdd" />
    </group>
</vector>
''')
