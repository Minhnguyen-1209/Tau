/* Tau · trò chơi bổ sung: menu mới, Xếp hình, Xếp khối, và các trò thư giãn */
(function(){
var _best=best;
function rr(x,a,b,w,h,r){x.beginPath();if(x.roundRect)x.roundRect(a,b,w,h,r);else x.rect(a,b,w,h)}
function mix(hex,t){var n=parseInt(hex.slice(1),16),r=n>>16,g=n>>8&255,b=n&255;function f(v){return Math.round(v+(t>0?(255-v)*t:v*t))}return'rgb('+f(r)+','+f(g)+','+f(b)+')'}
function pick(a){return a[Math.floor(Math.random()*a.length)]}
function ge(id){return document.getElementById(id)}

/* ================= MENU ================= */
var TAB='g';try{TAB=localStorage.getItem('tau_gtab')||'g'}catch(e){}
var GAMES=[
 ['tetris','🧱','Xếp hình',function(){return'Kỷ lục '+best('tetris')},'#FDE3CC'],
 ['blocks','🟧','Xếp khối',function(){return'Kỷ lục '+best('blocks')},'#FFE9B8'],
 ['snake','🐍','Rắn săn mồi',function(){return'Kỷ lục '+['D','V','K'].map(function(k){return best('snake'+k)}).join('·')},'#D9F2D0'],
 ['drive','🚗','Lái xe giờ cao điểm',function(){return'Kỷ lục '+best('drive')},'#D6E8FF'],
 ['pen','⚽','Sút penalty',function(){return'Thắng '+best('pen')},'#DDF3E0'],
 ['g2048','🧮','2048',function(){return'Kỷ lục '+best('g2048')},'#FFE0D2'],
 ['caro','⭕','Cờ caro',function(){return'Thắng máy '+best('caro')},'#EBDDFB'],
 ['sudoku','🔢','Sudoku',function(){return typeof sdSaved=='function'&&sdSaved()?'Có ván dở':'Dễ · Vừa · Khó'},'#FBE3EE'],
 ['mem','🃏','Lật thẻ',function(){return best('mem_inv')?(1000-best('mem_inv'))+' lượt':'Ghép cặp'},'#FFF1C2']];
var CALM=[
 ['st:pet','🐶','Nuôi Bơ',function(){return'Cún cưng: xoa đầu, ném bóng'},'#FFE6D5'],
 ['st:bub','🫧','Nổ bóng bóng',function(){return'Chạm là nổ, nghe đã tai'},'#DFF1FB'],
 ['st:slime','🟣','Slime',function(){return'Bóp, kéo, nặn thoải mái'},'#EBDDFB'],
 ['st:draw','🎨','Vẽ tự do',function(){return'Vẽ bằng ngón tay'},'#FFF1C2'],
 ['st:sand','⏳','Cát rơi',function(){return'Cát chảy theo tay bạn'},'#FBEFD2'],
 ['st:pop','🔘','Bấm bóng bóp',function(){return'Pop-it vô tận'},'#FBE3EE'],
 ['st:ball','✨','Bóng phát sáng',function(){return'Nảy và toả sáng'},'#E6E8FA'],
 ['breath','🌬️','Thở cùng Tau',function(){return'Hít sâu 1–5 phút'},'#E2F3EA'],
 ['sounds','🌧️','Âm thanh ngủ',function(){return'Mưa, sóng, gió, lửa'},'#E6E8FA'],
 ['piano','🎹','Đàn thư giãn',function(){return'Chạm là có giai điệu'},'#FCE6EF'],
 ['lights','💡','Tắt đèn',function(){return'Đố vui nhẹ nhàng · '+(best('lights_inv')?(1000-best('lights_inv'))+' lượt':'—')},'#FFF2CC'],
 ['zen','🪷','Hoa nở',function(){return'Chạm để hoa nở, không điểm'},'#FBE0E6']];
menu=function(){leave();exitFs();if(typeof stressT!='undefined'&&stressT){clearTimeout(stressT);stressT=null}
curG=null;var L=TAB=='g'?GAMES:CALM;
var tot=GAMES.length+CALM.length;
var h='<h1>Giải trí</h1><div class="gtabs"><button data-t="g" class="'+(TAB=='g'?'on':'')+'">🎮 Trò chơi <i>'+GAMES.length+'</i></button><button data-t="c" class="'+(TAB=='c'?'on':'')+'">🌿 Thư giãn <i>'+CALM.length+'</i></button></div>';
h+='<div class="ghero">'+(TAB=='g'?'<b>Chơi vài ván cho đầu óc nhẹ đi</b><span>Chơi trong Tau không bị tính vào thời gian giải trí.</span>':'<b>Chậm lại một chút</b><span>Không điểm số, không áp lực. Hợp để nghỉ giữa giờ học hoặc trước khi ngủ.</span>')+'</div>';
h+=gstat();h+='<div class="gtiles">';
L.forEach(function(g){h+='<button data-g="'+g[0]+'" style="--bg:'+g[4]+'"><em>'+g[1]+'</em><b>'+g[2]+'</b><small>'+g[3]()+gtm(g[0])+'</small></button>'});
h+='</div><div style="font-size:12px;color:var(--tau-muted);text-align:center;margin-top:14px">Chơi có chừng mực nhé.</div>';
A.innerHTML=h;
var lb=A.querySelector('#glim');if(lb)lb.onclick=function(){var o=[0,20,30,45,60,90,120],i=o.indexOf(glim());try{localStorage.setItem('tau_glimit',o[(i+1)%o.length])}catch(e){}glimExtra=0;menu()};
A.querySelectorAll('.gtabs button').forEach(function(b){b.onclick=function(){TAB=b.dataset.t;try{localStorage.setItem('tau_gtab',TAB)}catch(e){}menu()}});
A.querySelectorAll('.gtiles button').forEach(function(b){b.onclick=function(){var g=b.dataset.g;if(g.indexOf('st:')==0)ST[g.slice(3)]();else G[g]()}})};
stFrame=function(t,html){frame('','<div style="font-weight:bold;margin-bottom:8px">'+t+'</div>'+html,menu)};

/* Co khung game vua man hinh: toan bo ban choi + nut dieu khien nam gon, khong phai cuon */
var _frame0=frame;
function fitCanvas(){var c=document.querySelector('#c');if(!c||c.tagName!=='CANVAS')return;
 var cw=c.width,ch=c.height,below=0,e=c.nextElementSibling;
 c.style.width='100%';c.style.maxWidth='none';c.style.height='auto';
 while(e){var cs=getComputedStyle(e);below+=e.offsetHeight+(parseFloat(cs.marginTop)||0)+(parseFloat(cs.marginBottom)||0);e=e.nextElementSibling}
 var top=c.getBoundingClientRect().top+(window.pageYOffset||0);
 var availH=window.innerHeight-top-below-12;
 var par=c.parentElement,maxW=par?par.clientWidth:c.clientWidth;
 var w=Math.max(250,Math.min(maxW,availH*cw/ch,cw*1.15));
 c.style.width=w+'px';c.style.display='block';c.style.marginLeft='auto';c.style.marginRight='auto'}
frame=function(){var r=_frame0.apply(this,arguments);window.scrollTo(0,0);fitCanvas();setTimeout(fitCanvas,150);return r};
window.addEventListener('resize',function(){setTimeout(fitCanvas,100)});
/* Luon cho phep cuon trang khi dang o menu */
setInterval(function(){if(document.querySelector('.gtiles')&&document.body.style.touchAction!=='pan-y')document.body.style.touchAction='pan-y'},400);
G.stress=function(){TAB='c';menu()};
var st=document.createElement('style');st.textContent='#sc{aspect-ratio:auto!important;display:inline!important;border:0!important;font-size:15px!important;color:var(--tau-orange-dark)!important;font-weight:700!important;width:auto!important}.gtabs{display:flex;gap:4px;background:#F7EADD;padding:4px;border-radius:16px;margin:10px 0 12px}.gtabs button{flex:1;background:transparent!important;color:var(--tau-muted)!important;border:0!important;border-radius:12px;padding:11px 6px;font-weight:700;font-size:15px;box-shadow:none}.gtabs button.on{background:#fff!important;color:var(--tau-orange-dark)!important;box-shadow:0 2px 8px rgba(103,67,38,.12)}.gtabs i{font-style:normal;font-size:11px;background:#FFE5D2;color:#A94312;border-radius:9px;padding:1px 7px;margin-left:4px}.ghero{background:linear-gradient(125deg,#E98242,#D96D30);color:#fff;border-radius:20px;padding:16px 18px;margin-bottom:12px;box-shadow:0 8px 20px rgba(217,109,48,.22)}.ghero b{display:block;font-size:17px}.ghero span{display:block;font-size:13px;opacity:.92;margin-top:3px}.gtiles{display:grid;grid-template-columns:1fr 1fr;gap:10px}.gtiles button{background:var(--bg)!important;color:var(--tau-ink)!important;border:1px solid rgba(0,0,0,.04)!important;border-radius:20px;padding:16px 12px;text-align:left;display:flex;flex-direction:column;gap:2px;min-height:112px;box-shadow:var(--tau-shadow)}.gtiles em{font-style:normal;font-size:34px;line-height:1.1}.gtiles b{font-size:16px;margin-top:6px}.gtiles small{font-size:12px;color:#7a6455!important}.pbar{display:flex;gap:6px;margin-top:8px}.pbar button{flex:1;padding:15px 0;font-size:18px;border-radius:14px;touch-action:none;user-select:none}.chp{display:flex;gap:6px;margin:8px 0;flex-wrap:wrap}.chp button{padding:8px 14px;border-radius:999px;font-size:13px}.chp button.on{background:var(--tau-orange)!important;color:#fff!important}';
document.head.appendChild(st);

/* ================= XẾP HÌNH ================= */
G.tetris=function(){
var diff='V',N=10,M=20,CS=22,OX=8,OY=8,W=348,H=456;
frame('','<div class="lvs" id="lvT"><button data-l="D">Dễ</button><button data-l="V" class="on">Vừa</button><button data-l="K">Khó</button></div><canvas id="c" width="348" height="456" style="width:100%;max-width:380px;margin:0 auto;display:block;touch-action:none"></canvas><div class="msg" id="m"></div><div class="pbar"><button class="b w" data-a="L">◀</button><button class="b w" data-a="R">▶</button><button class="b" data-a="O">⟳</button><button class="b w" data-a="D">▼</button><button class="b w" data-a="H">⤓</button><button class="b w" data-a="K">⇄</button></div><div style="font-size:12px;color:#6B7280;text-align:center;margin-top:8px">Vuốt ngang để dịch · chạm để xoay · vuốt xuống để hạ · vuốt nhanh xuống để thả · ⇄ cất khối</div><button class="b" id="nw" style="width:100%;margin-top:8px">🔄 Ván mới</button>');
var C=ge('c'),x=C.getContext('2d');
var SH={I:[[0,0,0,0],[1,1,1,1],[0,0,0,0],[0,0,0,0]],O:[[1,1],[1,1]],T:[[0,1,0],[1,1,1],[0,0,0]],S:[[0,1,1],[1,1,0],[0,0,0]],Z:[[1,1,0],[0,1,1],[0,0,0]],J:[[1,0,0],[1,1,1],[0,0,0]],L:[[0,0,1],[1,1,1],[0,0,0]]};
var CL={I:'#22C7E0',O:'#FACC15',T:'#A855F7',S:'#4ADE80',Z:'#F87171',J:'#60A5FA',L:'#FB923C'};
var bd,p,nxt,hold,canHold,sc,ln,lv,over,acc,last,raf,on=true,bag,flash,paused=false,sd;
function rot(m,d){var n=m.length,r=[];for(var i=0;i<n;i++){r.push([]);for(var j=0;j<n;j++)r[i][j]=d>0?m[n-1-j][i]:m[j][n-1-i]}return r}
function hit(m,px,py){for(var r=0;r<m.length;r++)for(var c=0;c<m[r].length;c++)if(m[r][c]){var X=px+c,Y=py+r;if(X<0||X>=N||Y>=M)return true;if(Y>=0&&bd[Y][X])return true}return false}
function refill(){var a='IOTSZJL'.split('');for(var i=a.length-1;i>0;i--){var j=Math.floor(Math.random()*(i+1)),t=a[i];a[i]=a[j];a[j]=t}bag=bag.concat(a)}
function take(){if(bag.length<7)refill();return bag.shift()}
function spawn(k){var m=SH[k].map(function(r){return r.slice()});p={k:k,m:m,x:Math.floor((N-m.length)/2),y:k=='I'?-1:0};canHold=true;if(hit(p.m,p.x,p.y)){over=true;_best('tetris',sc);ge('m').textContent='Hết chỗ! Điểm: '+sc+' · Kỷ lục '+best('tetris');beep(150,.3);buzz(80)}}
function nextPiece(){spawn(nxt.shift());nxt.push(take())}
function delay(){var b=diff=='D'?900:diff=='K'?480:700;return Math.max(70,b-(lv-1)*48)}
function ghostY(){var y=p.y;while(!hit(p.m,p.x,y+1))y++;return y}
function lock(){for(var r=0;r<p.m.length;r++)for(var c=0;c<p.m[r].length;c++)if(p.m[r][c]&&p.y+r>=0)bd[p.y+r][p.x+c]=CL[p.k];
 var rows=[];for(var y=0;y<M;y++)if(bd[y].every(Boolean))rows.push(y);
 if(rows.length){flash={rows:rows,t:0};sc+=[0,100,300,500,800][rows.length]*lv;ln+=rows.length;lv=1+Math.floor(ln/10)+(diff=='K'?3:0);beep(520+rows.length*90,.18);buzz(25)}else{beep(200,.04)}
 _best('tetris',sc);if(!rows.length)nextPiece()}
function clearRows(){var rs=flash.rows;for(var i=rs.length-1;i>=0;i--){bd.splice(rs[i],1);bd.unshift(Array(N).fill(0))}flash=null;nextPiece()}
function act(a){if(over||flash||paused)return;
 if(a=='L'&&!hit(p.m,p.x-1,p.y))p.x--;else if(a=='R'&&!hit(p.m,p.x+1,p.y))p.x++;
 else if(a=='O'||a=='Z'){var r=rot(p.m,a=='O'?1:-1),ks=p.k=='O'?[0]:[0,-1,1,-2,2];for(var i=0;i<ks.length;i++){if(!hit(r,p.x+ks[i],p.y)){p.m=r;p.x+=ks[i];break}if(!hit(r,p.x+ks[i],p.y-1)){p.m=r;p.x+=ks[i];p.y--;break}}}
 else if(a=='D'){if(!hit(p.m,p.x,p.y+1)){p.y++;sc+=1;acc=0}else lock()}
 else if(a=='H'){var g=ghostY();sc+=(g-p.y)*2;p.y=g;buzz(20);lock()}
 else if(a=='K'&&canHold){var k=p.k;if(hold){var h=hold;hold=k;spawn(h)}else{hold=k;nextPiece()}canHold=false;beep(400,.05)}}
function blk(cx,cy,s,col,al){x.globalAlpha=al==null?1:al;var g=x.createLinearGradient(cx,cy,cx,cy+s);g.addColorStop(0,mix(col,.4));g.addColorStop(1,mix(col,-.12));x.fillStyle=g;rr(x,cx+1,cy+1,s-2,s-2,5);x.fill();x.fillStyle='rgba(255,255,255,.4)';rr(x,cx+4,cy+3,s-8,3,2);x.fill();x.globalAlpha=1}
function mini(k,bx,by,bw,bh){if(!k)return;var m=SH[k],s=15,minr=9,maxr=-1,minc=9,maxc=-1;for(var r=0;r<m.length;r++)for(var c=0;c<m[r].length;c++)if(m[r][c]){minr=Math.min(minr,r);maxr=Math.max(maxr,r);minc=Math.min(minc,c);maxc=Math.max(maxc,c)}
 var w=(maxc-minc+1)*s,h=(maxr-minr+1)*s,ox=bx+(bw-w)/2,oy=by+(bh-h)/2;for(var r2=minr;r2<=maxr;r2++)for(var c2=minc;c2<=maxc;c2++)if(m[r2][c2])blk(ox+(c2-minc)*s,oy+(r2-minr)*s,s,CL[k])}
function panel(y,h,t){x.fillStyle='#FFF1E3';rr(x,246,y,94,h,14);x.fill();x.fillStyle='#A07A60';x.font='bold 11px Segoe UI,Arial';x.textAlign='center';x.fillText(t,293,y+15)}
function draw(){x.clearRect(0,0,W,H);x.fillStyle='#FFFBF5';x.fillRect(0,0,W,H);
 x.fillStyle='#2B2118';rr(x,OX-4,OY-4,N*CS+8,M*CS+8,12);x.fill();x.fillStyle='#3A2D22';x.fillRect(OX,OY,N*CS,M*CS);
 x.strokeStyle='rgba(255,255,255,.05)';x.lineWidth=1;for(var i=1;i<N;i++){x.beginPath();x.moveTo(OX+i*CS,OY);x.lineTo(OX+i*CS,OY+M*CS);x.stroke()}for(var j=1;j<M;j++){x.beginPath();x.moveTo(OX,OY+j*CS);x.lineTo(OX+N*CS,OY+j*CS);x.stroke()}
 for(var y=0;y<M;y++)for(var c=0;c<N;c++)if(bd[y][c])blk(OX+c*CS,OY+y*CS,CS,bd[y][c]);
 if(flash){var a=Math.min(1,flash.t/.25);flash.rows.forEach(function(r){x.fillStyle='rgba(255,255,255,'+(.9*(1-a))+')';x.fillRect(OX,OY+r*CS,N*CS,CS)})}
 if(!over&&!flash){var gy=ghostY();for(var r=0;r<p.m.length;r++)for(var c2=0;c2<p.m[r].length;c2++)if(p.m[r][c2]){if(gy+r>=0){x.strokeStyle=CL[p.k];x.globalAlpha=.55;x.lineWidth=2;rr(x,OX+(p.x+c2)*CS+2,OY+(gy+r)*CS+2,CS-4,CS-4,4);x.stroke();x.globalAlpha=1}}
  for(var r3=0;r3<p.m.length;r3++)for(var c3=0;c3<p.m[r3].length;c3++)if(p.m[r3][c3]&&p.y+r3>=0)blk(OX+(p.x+c3)*CS,OY+(p.y+r3)*CS,CS,CL[p.k])}
 panel(8,64,'CẤT');mini(hold,246,20,94,52);if(hold&&!canHold){x.fillStyle='rgba(255,251,245,.55)';rr(x,246,8,94,64,14);x.fill()}
 panel(80,150,'TIẾP');for(var n=0;n<3;n++)mini(nxt[n],246,96+n*44,94,44);
 panel(238,64,'ĐIỂM');x.fillStyle='#33251D';x.font='bold 22px Segoe UI,Arial';x.fillText(String(sc),293,284);
 panel(310,64,'CẤP');x.fillStyle='#E96824';x.font='bold 26px Segoe UI,Arial';x.fillText(String(lv),293,358);
 panel(382,58,'HÀNG');x.fillStyle='#33251D';x.font='bold 20px Segoe UI,Arial';x.fillText(String(ln),293,424);
 if(over){x.fillStyle='rgba(30,20,10,.6)';rr(x,OX,OY,N*CS,M*CS,8);x.fill();x.fillStyle='#fff';x.font='bold 24px Segoe UI,Arial';x.fillText('HẾT CHỖ',OX+N*CS/2,OY+M*CS/2)}}
function frameLoop(ts){if(!on)return;raf=requestAnimationFrame(frameLoop);var dt=Math.min(.05,(ts-last)/1000||0);last=ts;
 if(!over&&!paused){if(flash){flash.t+=dt;if(flash.t>.3)clearRows()}else{acc+=dt*1000;var d=sd?55:delay();if(acc>=d){acc=0;if(!hit(p.m,p.x,p.y+1)){p.y++;if(sd)sc++}else lock()}}}
 draw();ge('sc').textContent='Điểm '+sc+' · Kỷ lục '+best('tetris')}
function init(){bd=[];for(var i=0;i<M;i++)bd.push(Array(N).fill(0));bag=[];sc=0;ln=0;lv=diff=='K'?4:1;over=false;acc=0;flash=null;hold=null;canHold=true;sd=false;nxt=[take(),take(),take()];nextPiece();ge('m').textContent=''}
/* điều khiển */
document.querySelectorAll('#lvT button').forEach(function(b){b.onclick=function(){diff=b.dataset.l;document.querySelectorAll('#lvT button').forEach(function(o){o.className=o===b?'on':''});init()}});
ge('nw').onclick=init;
document.querySelectorAll('.pbar button').forEach(function(b){var a=b.dataset.a,tm=null,iv=null;function stopR(){clearTimeout(tm);clearInterval(iv);if(a=='D')sd=false}
 b.addEventListener('pointerdown',function(e){e.preventDefault();act(a);if(a=='L'||a=='R'||a=='D'){if(a=='D')sd=true;tm=setTimeout(function(){iv=setInterval(function(){if(a!='D')act(a)},70)},200)}});
 ['pointerup','pointercancel','pointerleave'].forEach(function(n){b.addEventListener(n,stopR)})});
var g0=null;
C.addEventListener('pointerdown',function(e){e.preventDefault();try{C.setPointerCapture(e.pointerId)}catch(z){}g0={x:e.clientX,y:e.clientY,ax:e.clientX,ay:e.clientY,t:Date.now(),moved:false,hd:false}});
C.addEventListener('pointermove',function(e){if(!g0)return;var k=C.getBoundingClientRect().width/W,cs=CS*k;var dx=e.clientX-g0.ax,dy=e.clientY-g0.ay;
 if(Math.hypot(e.clientX-g0.x,e.clientY-g0.y)>10)g0.moved=true;
 while(dx>=cs*.9){act('R');g0.ax+=cs;dx-=cs}while(dx<=-cs*.9){act('L');g0.ax-=cs;dx+=cs}
 if(dy>=cs*1.1&&Math.abs(dy)>Math.abs(e.clientX-g0.x)){act('D');g0.ay+=cs*1.1}});
function up(e){if(!g0)return;var dt=Date.now()-g0.t,dy=e.clientY-g0.y,dx=e.clientX-g0.x;
 if(!g0.moved&&dt<300)act('O');else if(dy>60&&dy/dt>.6&&Math.abs(dy)>Math.abs(dx)*1.5)act('H');g0=null}
C.addEventListener('pointerup',up);C.addEventListener('pointercancel',function(){g0=null});
function key(e){var m={ArrowLeft:'L',ArrowRight:'R',ArrowUp:'O',ArrowDown:'D',' ':'H',z:'Z',Z:'Z',c:'K',C:'K',x:'O',X:'O'}[e.key];if(m){e.preventDefault();act(m)}}
document.addEventListener('keydown',key);
function vis(){paused=document.hidden;if(!paused)last=performance.now()}document.addEventListener('visibilitychange',vis);
last=performance.now();raf=requestAnimationFrame(frameLoop);
stop=function(){on=false;cancelAnimationFrame(raf);document.removeEventListener('keydown',key);document.removeEventListener('visibilitychange',vis)};
init()};

/* ================= XẾP KHỐI ================= */
G.blocks=function(){
var N=8,CS=40,GX=20,GY=14,W=360,H=520,TY=372;
frame('','<canvas id="c" width="360" height="520" style="width:100%;max-width:400px;margin:0 auto;display:block;touch-action:none"></canvas><div class="msg" id="m">Kéo khối vào bảng. Lấp đầy hàng hoặc cột để xoá.</div><button class="b" id="nw" style="width:100%;margin-top:6px">🔄 Ván mới</button>');
var c=ge('c'),x=c.getContext('2d');
var PCS=[[[1]],[[1,1]],[[1],[1]],[[1,1,1]],[[1],[1],[1]],[[1,1,1,1]],[[1],[1],[1],[1]],[[1,1,1,1,1]],[[1],[1],[1],[1],[1]],[[1,1],[1,1]],[[1,1,1],[1,1,1],[1,1,1]],[[1,0],[1,0],[1,1]],[[0,1],[0,1],[1,1]],[[1,1,1],[1,0,0],[1,0,0]],[[1,1,1],[0,0,1],[0,0,1]],[[1,1],[1,0]],[[1,1],[0,1]],[[1,0],[1,1]],[[0,1],[1,1]],[[1,1,0],[0,1,1]],[[0,1,1],[1,1,0]],[[0,1,0],[1,1,1]],[[1,1,1],[0,1,0]],[[1,1,1],[1,1,0]],[[1,1],[1,1],[1,1]]];
var COLS=['#F97316','#FACC15','#4ADE80','#38BDF8','#A78BFA','#F472B6','#FB7185','#2DD4BF'];
var bd,tray,sc,over,drag,fx,raf,on=true,last,combo,lines;
function empty(){bd=[];for(var i=0;i<N;i++)bd.push(Array(N).fill(0))}
function fits(m,gx,gy){for(var r=0;r<m.length;r++)for(var q=0;q<m[r].length;q++)if(m[r][q]){var X=gx+q,Y=gy+r;if(X<0||Y<0||X>=N||Y>=N||bd[Y][X])return false}return true}
function canAny(m){for(var y=0;y<N;y++)for(var xx=0;xx<N;xx++)if(fits(m,xx,y))return true;return false}
function fill3(){for(var tries=0;tries<30;tries++){tray=[];for(var i=0;i<3;i++)tray.push({m:pick(PCS),c:pick(COLS)});if(tray.some(function(t){return canAny(t.m)}))break}}
function init(){empty();sc=0;over=false;drag=null;fx=[];combo=0;lines=0;fill3();ge('m').textContent='Kéo khối vào bảng. Lấp đầy hàng hoặc cột để xoá.'}
function slotRect(i){return{x:14+i*114,y:TY,w:104,h:132}}
function pcSize(m){return{w:m[0].length,h:m.length}}
function place(t,gx,gy){var n=0;for(var r=0;r<t.m.length;r++)for(var q=0;q<t.m[r].length;q++)if(t.m[r][q]){bd[gy+r][gx+q]=t.c;n++}
 var rows=[],cols=[];for(var y=0;y<N;y++)if(bd[y].every(Boolean))rows.push(y);for(var xx=0;xx<N;xx++){var f=true;for(var y2=0;y2<N;y2++)if(!bd[y2][xx]){f=false;break}if(f)cols.push(xx)}
 var cl=rows.length+cols.length,add=n;
 if(cl){combo++;add+=cl*10*cl+combo*5;lines+=cl;var seen={};rows.forEach(function(r){for(var i=0;i<N;i++){seen[r*N+i]=1}});cols.forEach(function(cc){for(var i=0;i<N;i++){seen[i*N+cc]=1}});
  Object.keys(seen).forEach(function(k){var yy=Math.floor(k/N),x2=k%N;fx.push({x:x2,y:yy,c:bd[yy][x2],t:0});bd[yy][x2]=0});beep(500+cl*110,.2);buzz(30);
  ge('m').textContent=cl>1?'Tuyệt! '+cl+' hàng cùng lúc'+(combo>1?' · chuỗi x'+combo:''):'Xoá 1 hàng'+(combo>1?' · chuỗi x'+combo:'')}
 else{combo=0;beep(260,.05)}
 sc+=add;_best('blocks',sc)}
function ended(){return tray.every(function(t){return !t})}
function check(){if(ended())fill3();if(tray.every(function(t){return !t||!canAny(t.m)})){over=true;_best('blocks',sc);ge('m').textContent='Hết chỗ rồi! Điểm '+sc+' · Kỷ lục '+best('blocks');beep(150,.3);buzz(70)}}
function ptr(e){var r=c.getBoundingClientRect(),k=W/r.width;return[(e.clientX-r.left)*k,(e.clientY-r.top)*k,e.pointerType]}
function anchor(){var t=tray[drag.i],s=pcSize(t.m),lift=drag.touch?70:10;var tlx=drag.x-s.w*CS/2,tly=drag.y-s.h*CS/2-lift;return{gx:Math.round((tlx-GX)/CS),gy:Math.round((tly-GY)/CS),tlx:tlx,tly:tly}}
c.addEventListener('pointerdown',function(e){e.preventDefault();if(over)return;try{c.setPointerCapture(e.pointerId)}catch(z){}var p=ptr(e);for(var i=0;i<3;i++){var s=slotRect(i);if(tray[i]&&p[0]>=s.x&&p[0]<=s.x+s.w&&p[1]>=s.y-10&&p[1]<=s.y+s.h+30){drag={i:i,x:p[0],y:p[1],touch:p[2]!='mouse'};break}}});
c.addEventListener('pointermove',function(e){if(!drag)return;var p=ptr(e);drag.x=p[0];drag.y=p[1]});
function drop(e){if(!drag)return;var a=anchor(),t=tray[drag.i];if(fits(t.m,a.gx,a.gy)){place(t,a.gx,a.gy);tray[drag.i]=null;check()}drag=null}
c.addEventListener('pointerup',drop);c.addEventListener('pointercancel',function(){drag=null});
ge('nw').onclick=init;
function cell(px,py,s,col,al){x.globalAlpha=al==null?1:al;var g=x.createLinearGradient(px,py,px,py+s);g.addColorStop(0,mix(col,.38));g.addColorStop(1,mix(col,-.1));x.fillStyle=g;rr(x,px+1,py+1,s-2,s-2,6);x.fill();x.fillStyle='rgba(255,255,255,.4)';rr(x,px+5,py+4,s-12,4,2);x.fill();x.globalAlpha=1}
function draw(dt){x.clearRect(0,0,W,H);x.fillStyle='#FFF8F0';x.fillRect(0,0,W,H);
 x.fillStyle='#4A372B';rr(x,GX-6,GY-6,N*CS+12,N*CS+12,16);x.fill();
 for(var y=0;y<N;y++)for(var xx=0;xx<N;xx++){x.fillStyle=(xx+y)%2?'#5B473B':'#54402F';rr(x,GX+xx*CS+1,GY+y*CS+1,CS-2,CS-2,5);x.fill();if(bd[y][xx])cell(GX+xx*CS,GY+y*CS,CS,bd[y][xx])}
 var gh=null;if(drag){var a=anchor(),t=tray[drag.i];if(fits(t.m,a.gx,a.gy)){gh=a;for(var r=0;r<t.m.length;r++)for(var q=0;q<t.m[r].length;q++)if(t.m[r][q])cell(GX+(a.gx+q)*CS,GY+(a.gy+r)*CS,CS,t.c,.4)}}
 for(var i=fx.length-1;i>=0;i--){var f=fx[i];f.t+=dt;if(f.t>.4){fx.splice(i,1);continue}var u=f.t/.4,s=CS*(1-u*.6);x.globalAlpha=1-u;cell(GX+f.x*CS+(CS-s)/2,GY+f.y*CS+(CS-s)/2,s,f.c);x.globalAlpha=1}
 x.fillStyle='#FFF0E3';rr(x,6,TY-14,W-12,H-TY+8,18);x.fill();
 for(var k=0;k<3;k++){var t2=tray[k];if(!t2)continue;var sr=slotRect(k),sz=pcSize(t2.m),cs2=Math.min(28,Math.min((sr.w-8)/sz.w,(sr.h-8)/sz.h));if(drag&&drag.i==k)continue;var ox=sr.x+(sr.w-sz.w*cs2)/2,oy=sr.y+(sr.h-sz.h*cs2)/2;for(var r2=0;r2<t2.m.length;r2++)for(var q2=0;q2<t2.m[r2].length;q2++)if(t2.m[r2][q2])cell(ox+q2*cs2,oy+r2*cs2,cs2,t2.c,canAny(t2.m)?1:.35)}
 if(drag){var a2=anchor(),t3=tray[drag.i];for(var r3=0;r3<t3.m.length;r3++)for(var q3=0;q3<t3.m[r3].length;q3++)if(t3.m[r3][q3])cell(a2.tlx+q3*CS,a2.tly+r3*CS,CS,t3.c,.95)}
  if(over){x.fillStyle='rgba(30,20,10,.6)';x.fillRect(0,0,W,H);x.fillStyle='#fff';x.textAlign='center';x.font='bold 30px Segoe UI,Arial';x.fillText('HẾT CHỖ',W/2,H/2-8);x.font='16px Segoe UI,Arial';x.fillText('Điểm '+sc,W/2,H/2+22)}}
function loop(ts){if(!on)return;raf=requestAnimationFrame(loop);var dt=Math.min(.05,(ts-last)/1000||0);last=ts;draw(dt);ge('sc').textContent='Điểm '+sc+' · Kỷ lục '+best('blocks')}
last=performance.now();raf=requestAnimationFrame(loop);
stop=function(){on=false;cancelAnimationFrame(raf)};
init()};

/* ================= THỞ CÙNG TAU ================= */
G.breath=function(){
var PAT={A:{n:'Thư giãn 4-4-6',s:[['Hít vào',4],['Giữ',4],['Thở ra',6]]},B:{n:'Ngủ ngon 4-7-8',s:[['Hít vào',4],['Giữ',7],['Thở ra',8]]},C:{n:'Cân bằng 5-5',s:[['Hít vào',5],['Thở ra',5]]}},pat='A',mins=3;
frame('','<div class="chp" id="pt"></div><div class="chp" id="mn"></div><canvas id="c" width="360" height="360" style="width:100%;max-width:360px;margin:0 auto;display:block"></canvas><div class="msg" id="m"></div><button class="b" id="go" style="width:100%;margin-top:6px">▶ Bắt đầu</button>');
var c=ge('c'),x=c.getContext('2d'),run=false,t0=0,raf,on=true;
function chips(){var p=ge('pt');p.innerHTML='';Object.keys(PAT).forEach(function(k){var b=document.createElement('button');b.className='b w'+(k==pat?' on':'');b.textContent=PAT[k].n;b.onclick=function(){pat=k;chips()};p.appendChild(b)});var m=ge('mn');m.innerHTML='';[1,3,5].forEach(function(v){var b=document.createElement('button');b.className='b w'+(v==mins?' on':'');b.textContent=v+' phút';b.onclick=function(){mins=v;chips()};m.appendChild(b)})}
chips();
function cyc(){return PAT[pat].s.reduce(function(a,s){return a+s[1]},0)}
var lastPh='';
function draw(ts){if(!on)return;raf=requestAnimationFrame(draw);x.clearRect(0,0,360,360);var g=x.createRadialGradient(180,180,20,180,180,180);g.addColorStop(0,'#FFF1E3');g.addColorStop(1,'#FFF8F0');x.fillStyle=g;x.fillRect(0,0,360,360);
 var r=70,label='Sẵn sàng',sub='';
 if(run){var el=(ts-t0)/1000;if(el>=mins*60){run=false;ge('go').textContent='▶ Bắt đầu';ge('m').textContent='Xong rồi. Bạn đã thở đều '+mins+' phút. 🌿';beep(520,.5)}else{var cy=el%cyc(),acc=0,S=PAT[pat].s;for(var i=0;i<S.length;i++){if(cy<acc+S[i][1]){var u=(cy-acc)/S[i][1];label=S[i][0];sub=Math.ceil(S[i][1]-(cy-acc))+'';var k=S[i][0]=='Hít vào'?u:S[i][0]=='Giữ'?(i>0&&S[i-1][0]=='Hít vào'?1:0):1-u;r=70+k*80;if(label!=lastPh){lastPh=label;beep(label=='Hít vào'?330:label=='Thở ra'?260:300,.25);buzz(12)}break}acc+=S[i][1]}
  ge('m').textContent='Còn '+Math.ceil(mins*60-el)+' giây'}}
 for(var k2=3;k2>=1;k2--){x.fillStyle='rgba(233,130,66,'+(.08*k2)+')';x.beginPath();x.arc(180,180,r+k2*14,0,7);x.fill()}
 var gg=x.createRadialGradient(165,160,10,180,180,r);gg.addColorStop(0,'#FFB07A');gg.addColorStop(1,'#E96824');x.fillStyle=gg;x.beginPath();x.arc(180,180,r,0,7);x.fill();
 x.fillStyle='#fff';x.textAlign='center';x.textBaseline='middle';x.font='bold 22px Segoe UI,Arial';x.fillText(label,180,sub?170:180);if(sub){x.font='bold 30px Segoe UI,Arial';x.fillText(sub,180,200)}}
ge('go').onclick=function(){if(run){run=false;ge('go').textContent='▶ Bắt đầu';ge('m').textContent=''}else{run=true;t0=performance.now();lastPh='';ge('go').textContent='⏹ Dừng';ge('m').textContent=''}};
raf=requestAnimationFrame(draw);stop=function(){on=false;cancelAnimationFrame(raf)}};

/* ================= ÂM THANH NGỦ ================= */
G.sounds=function(){
frame('','<div style="font-size:14px;color:#6B7280;margin-bottom:8px">Bật một hoặc nhiều âm thanh rồi trộn theo ý bạn. Âm thanh tạo ngay trong máy, không cần mạng.</div><div id="sl"></div><div class="chp" id="tm"></div><div class="msg" id="m" style="min-height:22px"></div><div style="font-size:12px;color:#6B7280">Lưu ý: khi tắt màn hình, một số máy có thể dừng âm thanh của trình duyệt. Muốn nghe lúc ngủ, hãy để màn hình mờ.</div>');
var ac=null,master=null,defs=[['rain','🌧️','Mưa'],['sea','🌊','Sóng biển'],['wind','🍃','Gió'],['fire','🔥','Lửa trại'],['brown','☁️','Ồn nâu êm']],nodes={},vol={rain:.6,sea:.6,wind:.5,fire:.5,brown:.5},onS={},timer=null,endAt=0;
function ctx(){if(!ac){ac=new(window.AudioContext||window.webkitAudioContext)();master=ac.createGain();master.gain.value=1;master.connect(ac.destination)}if(ac.state=='suspended')ac.resume();return ac}
function noise(kind){var a=ctx(),len=a.sampleRate*4,b=a.createBuffer(1,len,a.sampleRate),d=b.getChannelData(0),l=0,b0=0,b1=0,b2=0;for(var i=0;i<len;i++){var w=Math.random()*2-1;if(kind=='brown'){l=(l+.02*w)/1.02;d[i]=l*3.5}else{b0=.99765*b0+w*.099;b1=.963*b1+w*.2965;b2=.57*b2+w*1.05;d[i]=(b0+b1+b2+w*.18)*.12}}
 var s=a.createBufferSource();s.buffer=b;s.loop=true;return s}
function build(k){var a=ctx(),g=a.createGain();g.gain.value=0;var src,out;
 if(k=='rain'){src=noise('pink');var hp=a.createBiquadFilter();hp.type='highpass';hp.frequency.value=900;var lp=a.createBiquadFilter();lp.type='lowpass';lp.frequency.value=7000;src.connect(hp);hp.connect(lp);lp.connect(g)}
 else if(k=='sea'){src=noise('brown');var lp2=a.createBiquadFilter();lp2.type='lowpass';lp2.frequency.value=600;var lf=a.createOscillator(),lg=a.createGain();lf.frequency.value=.1;lg.gain.value=.5;var am=a.createGain();am.gain.value=.55;lf.connect(lg);lg.connect(am.gain);src.connect(lp2);lp2.connect(am);am.connect(g);lf.start();nodes[k+'_lf']=lf}
 else if(k=='wind'){src=noise('pink');var bp=a.createBiquadFilter();bp.type='bandpass';bp.frequency.value=500;bp.Q.value=.8;var lf2=a.createOscillator(),lg2=a.createGain();lf2.frequency.value=.07;lg2.gain.value=300;lf2.connect(lg2);lg2.connect(bp.frequency);src.connect(bp);bp.connect(g);lf2.start();nodes[k+'_lf']=lf2}
 else if(k=='fire'){src=noise('brown');var lp3=a.createBiquadFilter();lp3.type='lowpass';lp3.frequency.value=900;src.connect(lp3);lp3.connect(g);var iv=setInterval(function(){if(!onS.fire||!ac)return;var o=a.createBufferSource(),bb=a.createBuffer(1,800,a.sampleRate),dd=bb.getChannelData(0);for(var i=0;i<800;i++)dd[i]=(Math.random()*2-1)*Math.pow(1-i/800,3);o.buffer=bb;var gg=a.createGain();gg.gain.value=vol.fire*(.2+Math.random()*.5);var f=a.createBiquadFilter();f.type='highpass';f.frequency.value=1500;o.connect(f);f.connect(gg);gg.connect(master);o.start()},260);nodes.fire_iv=iv}
 else{src=noise('brown');src.connect(g)}
 g.connect(master);src.start();nodes[k]={g:g,src:src}}
function setV(k){if(!nodes[k])return;nodes[k].g.gain.setTargetAtTime(onS[k]?vol[k]*(k=='brown'?.9:.7):0,ctx().currentTime,.4)}
function ui(){var h='';defs.forEach(function(d){h+='<div class="card" style="padding:10px 14px;margin-bottom:8px;display:flex;align-items:center;gap:10px"><button class="b '+(onS[d[0]]?'':'w')+'" data-k="'+d[0]+'" style="min-width:110px;text-align:left">'+d[1]+' '+d[2]+'</button><input type="range" min="0" max="100" value="'+Math.round(vol[d[0]]*100)+'" data-v="'+d[0]+'" style="flex:1"></div>'});ge('sl').innerHTML=h;
 document.querySelectorAll('#sl button').forEach(function(b){b.onclick=function(){var k=b.dataset.k;onS[k]=!onS[k];if(onS[k]&&!nodes[k])build(k);setV(k);ui()}});
 document.querySelectorAll('#sl input').forEach(function(i){i.oninput=function(){vol[i.dataset.v]=i.value/100;setV(i.dataset.v)}});
 var t=ge('tm');t.innerHTML='<span style="align-self:center;font-size:13px;color:#6B7280">Tự tắt sau:</span>';[0,15,30,60].forEach(function(m){var b=document.createElement('button');b.className='b w'+(m==cur?' on':'');b.textContent=m?m+' phút':'Không';b.onclick=function(){setTimer(m)};t.appendChild(b)})}
var cur=0;
function setTimer(m){cur=m;clearInterval(timer);if(m){endAt=Date.now()+m*60000;timer=setInterval(tick,1000)}else ge('m').textContent='';ui();if(m)tick()}
function tick(){var left=endAt-Date.now();if(left<=0){clearInterval(timer);if(master)master.gain.setTargetAtTime(0,ac.currentTime,3);ge('m').textContent='Đã tắt âm thanh. Chúc ngủ ngon 🌙';setTimeout(function(){defs.forEach(function(d){onS[d[0]]=false});if(ac)ac.suspend();ui()},9000);return}
 var fade=Math.min(1,left/20000);if(master)master.gain.value=fade;ge('m').textContent='Tắt sau '+Math.floor(left/60000)+':'+('0'+Math.floor(left/1000)%60).slice(-2)}
ui();
stop=function(){clearInterval(timer);if(nodes.fire_iv)clearInterval(nodes.fire_iv);Object.keys(nodes).forEach(function(k){try{if(nodes[k].src)nodes[k].src.stop();else if(nodes[k].stop)nodes[k].stop()}catch(e){}});try{ac&&ac.close()}catch(e){}ac=null;nodes={}}};

/* ================= ĐÀN THƯ GIÃN ================= */
G.piano=function(){
frame('','<div style="font-size:14px;color:#6B7280;margin-bottom:8px">Gam ngũ cung nên chạm kiểu nào cũng nghe êm. Chạm hoặc lướt ngón tay qua các phím.</div><div id="pk" style="display:grid;grid-template-columns:repeat(4,1fr);gap:8px"></div><div class="pbar"><button class="b" id="au">✨ Tự chơi</button></div><div class="msg" id="m"></div>');
var ac=null,notes=[261.63,293.66,329.63,392,440,523.25,587.33,659.25],cols=['#FDE3CC','#FFE9B8','#D9F2D0','#D6E8FF','#EBDDFB','#FBE3EE','#FFE0D2','#DDF3E0'],auto=null,names=['Đô','Rê','Mi','Sol','La','Đô','Rê','Mi'];
function play(i){if(!ac)ac=new(window.AudioContext||window.webkitAudioContext)();if(ac.state=='suspended')ac.resume();var t=ac.currentTime,f=notes[i];
 [[1,.16],[2,.04],[3,.015]].forEach(function(p){var o=ac.createOscillator(),g=ac.createGain();o.type=p[0]==1?'triangle':'sine';o.frequency.value=f*p[0];g.gain.setValueAtTime(0,t);g.gain.linearRampToValueAtTime(p[1],t+.01);g.gain.exponentialRampToValueAtTime(.0001,t+1.8);o.connect(g);g.connect(ac.destination);o.start(t);o.stop(t+1.9)});
 var el=ge('pk').children[i];el.style.transform='scale(.94)';setTimeout(function(){el.style.transform=''},120);buzz(8)}
var h='';notes.forEach(function(n,i){h+='<button data-i="'+i+'" style="background:'+cols[i]+'!important;color:#5a3d2b!important;border:0!important;border-radius:18px;height:96px;font-size:15px;font-weight:700;touch-action:none;transition:transform .1s">'+names[i]+'</button>'});ge('pk').innerHTML=h;
var down=false,lastI=-1;
function at(e){var el=document.elementFromPoint(e.clientX,e.clientY);return el&&el.dataset&&el.dataset.i!=null&&el.parentNode===ge('pk')?+el.dataset.i:-1}
ge('pk').addEventListener('pointerdown',function(e){e.preventDefault();down=true;var i=at(e);lastI=i;if(i>=0)play(i)});
ge('pk').addEventListener('pointermove',function(e){if(!down)return;var i=at(e);if(i>=0&&i!=lastI){lastI=i;play(i)}});
['pointerup','pointercancel'].forEach(function(n){window.addEventListener(n,function(){down=false;lastI=-1})});
ge('au').onclick=function(){if(auto){clearInterval(auto);auto=null;ge('au').textContent='✨ Tự chơi';return}ge('au').textContent='⏹ Dừng';var i=3;auto=setInterval(function(){i=Math.max(0,Math.min(7,i+pick([-2,-1,-1,0,1,1,2])));play(i)},520)};
stop=function(){clearInterval(auto);try{ac&&ac.close()}catch(e){}ac=null}};

/* ================= TẮT ĐÈN ================= */
G.lights=function(){
var lv='V',LV={D:{n:'Dễ',k:3},V:{n:'Vừa',k:6},K:{n:'Khó',k:10}};
frame('','<div class="lvs" id="lv"></div><div style="display:grid;grid-template-columns:repeat(5,1fr);gap:8px;max-width:360px;margin:8px auto" id="gd"></div><div class="msg" id="m"></div><button class="b" id="nw" style="width:100%;margin-top:6px">🔄 Màn mới</button><div style="font-size:12px;color:#6B7280;text-align:center;margin-top:8px">Chạm một ô sẽ đổi ô đó và 4 ô xung quanh. Tắt hết các đèn để thắng.</div>');
var g,mv,won;
function lvb(){var e=ge('lv');e.innerHTML='';Object.keys(LV).forEach(function(k){var b=document.createElement('button');b.textContent=LV[k].n;b.className=k==lv?'on':'';b.onclick=function(){lv=k;init()};e.appendChild(b)})}
function tog(i,j){[[0,0],[1,0],[-1,0],[0,1],[0,-1]].forEach(function(d){var a=i+d[0],b=j+d[1];if(a>=0&&b>=0&&a<5&&b<5)g[a][b]^=1})}
function draw(){var h='';for(var i=0;i<5;i++)for(var j=0;j<5;j++)h+='<button data-i="'+i+'" data-j="'+j+'" style="aspect-ratio:1;border-radius:16px;border:0!important;background:'+(g[i][j]?'linear-gradient(#FFE08A,#FBBF24)':'#E8DDD2')+'!important;box-shadow:'+(g[i][j]?'0 0 18px rgba(251,191,36,.7)':'inset 0 2px 4px rgba(0,0,0,.12)')+';transition:all .15s"></button>';ge('gd').innerHTML=h;
 ge('gd').querySelectorAll('button').forEach(function(b){b.onclick=function(){if(won)return;tog(+b.dataset.i,+b.dataset.j);mv++;beep(400+Math.random()*200,.06);buzz(8);draw();check()}});ge('sc').textContent='Lượt '+mv}
function check(){if(g.every(function(r){return r.every(function(v){return!v})})){won=true;var inv=1000-mv;_best('lights_inv',inv);ge('m').textContent='Tắt hết rồi! '+mv+' lượt 🎉';beep(800,.3)}}
function init(){do{g=[];for(var i=0;i<5;i++)g.push([0,0,0,0,0]);for(var k=0;k<LV[lv].k;k++)tog(Math.floor(Math.random()*5),Math.floor(Math.random()*5))}while(g.every(function(r){return r.every(function(v){return!v})}));mv=0;won=false;ge('m').textContent='';lvb();draw()}
ge('nw').onclick=init;init()};

/* ================= HOA NỞ ================= */
G.zen=function(){
frame('','<canvas id="c" width="360" height="520" style="width:100%;max-width:400px;margin:0 auto;display:block;touch-action:none;background:#FFF8F0"></canvas><div class="msg" id="m">Chạm hoặc rê tay để hoa nở</div><button class="b w" id="nw" style="width:100%;margin-top:6px">🧹 Dọn vườn</button>');
var c=ge('c'),x=c.getContext('2d'),fl=[],raf,on=true,last=0,down=false,lt=0;
var PAL=[['#F9A8D4','#FDE68A'],['#FDBA74','#FEF3C7'],['#C4B5FD','#FDE68A'],['#93C5FD','#FEF3C7'],['#FCA5A5','#FDE68A'],['#86EFAC','#FEF9C3']];
function add(px,py){var p=pick(PAL);fl.push({x:px,y:py,t:0,n:5+Math.floor(Math.random()*4),r:20+Math.random()*26,c:p[0],d:p[1],rot:Math.random()*6,life:0});if(fl.length>60)fl.shift()}
function pos(e){var r=c.getBoundingClientRect();return[(e.clientX-r.left)/r.width*360,(e.clientY-r.top)/r.height*520]}
c.addEventListener('pointerdown',function(e){e.preventDefault();down=true;var p=pos(e);add(p[0],p[1]);beep(500+Math.random()*400,.12);buzz(6);lt=performance.now()});
c.addEventListener('pointermove',function(e){if(!down)return;var now=performance.now();if(now-lt<120)return;lt=now;var p=pos(e);add(p[0],p[1])});
['pointerup','pointercancel'].forEach(function(n){c.addEventListener(n,function(){down=false})});
ge('nw').onclick=function(){fl=[]};
function draw(ts){if(!on)return;raf=requestAnimationFrame(draw);var dt=Math.min(.05,(ts-last)/1000||0);last=ts;x.clearRect(0,0,360,520);var g=x.createLinearGradient(0,0,0,520);g.addColorStop(0,'#FFF8F0');g.addColorStop(1,'#FDE9D6');x.fillStyle=g;x.fillRect(0,0,360,520);
 fl.forEach(function(f){f.t=Math.min(1,f.t+dt*1.1);f.life+=dt;var u=1-Math.pow(1-f.t,3),sway=Math.sin(f.life*1.3+f.x)*.08;x.save();x.translate(f.x,f.y);x.rotate(f.rot+sway);
  for(var i=0;i<f.n;i++){x.save();x.rotate(i/f.n*6.283);x.fillStyle=f.c;x.beginPath();x.ellipse(0,-f.r*u*.62,f.r*u*.34,f.r*u*.62,0,0,7);x.fill();x.restore()}
  x.fillStyle=f.d;x.beginPath();x.arc(0,0,f.r*u*.28,0,7);x.fill();x.restore()})}
raf=requestAnimationFrame(draw);stop=function(){on=false;cancelAnimationFrame(raf)}};

/* ================= LÁI XE (nhiều làn, giờ cao điểm, khúc cua) ================= */
G.drive=function(){
var NL=4,W=360,H=520,PY=410,CW=30,CH=54,K=5;
try{NL=+localStorage.getItem('tau_lanes')||4}catch(e){}
frame('','<div class="chp" id="ln"></div><canvas id="c" width="360" height="520" style="touch-action:none;width:100%;max-width:400px;margin:0 auto;display:block;border-radius:14px"></canvas><div class="msg" id="m"></div><div style="display:flex;gap:6px;margin-top:6px"><button class="b" id="dg" style="flex:1;padding:20px 0;font-size:16px;touch-action:none">⛽ Giữ để chạy · vẫn giữ rồi kéo trái/phải để đổi làn</button></div><button class="b" id="go" style="width:100%;margin-top:6px"></button>');
var c=ge('c'),x=c.getContext('2d'),RL,X0;
var st,pz,ps,px,pl,drift,cars,sc,raf,last,gas,flash,spawnT,shake=0,t0,ev,curve,curveT,curveDir,banner,bannerT,rush,rushLeft,nextCurve,nextRush,fingers={},rkT=14;
var COL=['#2563EB','#16A34A','#9333EA','#EAB308','#0891B2','#DB2777','#64748B','#F43F5E'];
function geo(){RL=Math.min(64,Math.floor(240/NL));X0=W/2-RL*NL/2+RL/2}
function lanesUI(){var e=ge('ln');e.innerHTML='<span style="align-self:center;font-size:13px;color:#6B7280">Số làn:</span>';[3,4,5].forEach(function(n){var b=document.createElement('button');b.className='b w'+(n==NL?' on':'');b.textContent=n;b.onclick=function(){NL=n;try{localStorage.setItem('tau_lanes',n)}catch(z){}init();lanesUI()};e.appendChild(b)})}
function upd(){ge('sc').textContent='Điểm '+Math.floor(sc)+' · Kỷ lục '+best('drive')}
function msg(s){ge('m').textContent=s}
function btn(){ge('go').textContent={ready:'▶ Bắt đầu',run:'⏸ Tạm dừng',pause:'▶ Tiếp tục',over:'↻ Chơi lại'}[st]}
function mk(z,lane,sp,ty){var o={z:z,x:lane,lane:lane,tgt:lane,sp:sp,want:sp,wt:2+Math.random()*4,sig:0,sigDir:0,cd:3+Math.random()*4,brake:0,col:pick(COL),len:CH,w:CW,ty:0};if(ty==1){o.ty=1;o.len=CH*1.75;o.w=CW*1.18;o.col=pick(['#E5E7EB','#9CA3AF','#F59E0B','#B45309']);o.sp=o.want=12+Math.random()*8}return o}
function init(){geo();st='ready';pz=0;ps=26;pl=Math.floor((NL-1)/2);px=pl;drift=0;sc=0;gas=0;spawnT=0;cars=[];fingers={};t0=0;curve=0;curveT=0;curveDir=0;banner='';bannerT=0;rush=false;rushLeft=0;nextCurve=12;nextRush=34;rkT=14;
for(var i=0;i<5;i++){var l=Math.floor(Math.random()*NL),z=40+i*30;if(!cars.some(function(o){return Math.abs(o.z-z)<24&&o.lane==l}))cars.push(mk(z,l,20+Math.random()*12))}
msg('Giữ ngón tay để chạy, vẫn giữ và kéo sang trái/phải để đổi làn. Nhả ra là giảm tốc.');upd();btn();draw()}
function ahead(me,mz,mx){var b=null,gap=1e9;
if(me!=='P'&&Math.abs(px-mx)<.8&&pz>mz&&pz-mz<gap){gap=pz-mz;b={sp:ps,gap:gap}}
for(var i=0;i<cars.length;i++){var o=cars[i];if(o===me)continue;if(Math.abs(o.x-mx)<.8&&o.z>mz&&o.z-mz<gap){gap=o.z-mz;b={sp:o.sp,gap:gap}}}return b}
function clear(z,l,self){if(Math.abs(pz-z)<30&&Math.abs(px-l)<1.2)return false;
for(var i=0;i<cars.length;i++){var o=cars[i];if(o===self)continue;if(Math.abs(o.z-z)<30&&(Math.abs(o.x-l)<1.2||Math.abs(o.tgt-l)<.5))return false}return true}
function shiftAt(y){var u=Math.max(0,PY-y)/PY;return curve*u*u}
function step(dt){
t0+=dt;
// sự kiện: khúc cua, giờ cao điểm
if(curveT>0){curveT-=dt;var u=1-curveT/curveDur;curve=curveDir*Math.sin(Math.min(1,Math.max(0,u))*Math.PI)*105;if(curveT<=0){curve=0;nextCurve=t0+14+Math.random()*10}}
else if(warnT>0){warnT-=dt;if(warnT<=0){curveT=curveDur=6.5}}
else if(t0>=nextCurve&&!rush){curveDir=Math.random()<.5?-1:1;warnT=2.4;banner=curveDir<0?'⬅ Cua trái phía trước · giảm ga':'Cua phải phía trước · giảm ga ➡';bannerT=2.4+6.5}
if(!rush&&t0>=nextRush&&curveT<=0&&warnT<=0){rush=true;rushLeft=20;banner='🚦 GIỜ CAO ĐIỂM · xe đông, đi chậm';bannerT=3.5;nextRush=t0+55+Math.random()*20}
if(rush){rushLeft-=dt;if(rushLeft<=0){rush=false;banner='Đường thông thoáng';bannerT=2}}
if(bannerT>0)bannerT-=dt;
var tgtS=ps;if(gas)tgtS=ps+24*dt;else tgtS=ps-22*dt;
var cap=rush?50:60;ps=Math.max(8,Math.min(cap,tgtS));pz+=ps*dt;sc+=ps*dt/10*(rush?1.6:1);
// trượt khi vào cua quá nhanh
if(Math.abs(curve)>8){var over=Math.max(0,ps-34);drift+=(curve>0?1:-1)*over*.016*dt*(Math.abs(curve)/105)}else drift*=Math.max(0,1-1.5*dt);
var d=pl-px+0;px+=Math.sign(d)*Math.min(Math.abs(d),2.8*dt);
var X=px+drift;
if(X<-.42||X>NL-1+.42){crash('Văng ra khỏi đường! Vào cua hãy nhả ga.');return}
spawnT-=dt;if(spawnT<=0){spawnT=rush?.32+Math.random()*.45:.75+Math.random()*1.1;var l=Math.floor(Math.random()*NL),z=pz+H/K+30;
if(clear(z,l,null)){var sp=rush?14+Math.random()*10:Math.min(46,20+Math.random()*16+sc/220);var tk=sc>30&&Math.random()<(rush?.24:.15);cars.push(mk(z,l,sp,tk?1:0))}}
rkT-=dt;if(rkT<=0&&sc>50&&warnT<=0&&curveT<=0){rkT=Math.max(5,13-sc/90)+Math.random()*6;var rl=Math.max(0,Math.min(NL-1,Math.round(pl)));var ro=mk(pz-72,rl,ps+18,0);ro.rk=1;ro.dv=17+Math.random()*7;ro.col='#DC2626';cars.push(ro);banner='⚠ Xe vượt ẩu từ phía sau!';bannerT=2.2;beep(330,.18);buzz(30)}
cars.forEach(function(o){
if(o.rk){o.sp=ps+o.dv;o.z+=o.sp*dt;return}
o.wt-=dt;if(o.wt<=0){o.wt=2+Math.random()*4;o.want=rush?13+Math.random()*12:16+Math.random()*(26+Math.min(10,sc/150));if(o.ty==1)o.want=Math.min(o.want,19)}
var f=ahead(o,o.z,o.x),sp=o.want;
if(f&&f.gap<36){sp=Math.min(sp,f.sp-(f.gap<18?6:0))}
var dv=sp-o.sp;if(dv>0)o.sp+=Math.min(dv,9*dt);else o.sp+=Math.max(dv,-20*dt);o.brake=dv<-1.5?1:0;
o.cd-=dt;
if(o.sig>0){o.sig-=dt;if(o.sig<=0){if(clear(o.z,o.lane+o.sigDir,o)){o.tgt=o.lane+o.sigDir}else{o.sigDir=0}o.sig=0}}
else if(o.tgt==o.lane&&o.cd<=0&&(!f||f.gap<40||Math.random()<.01)){var dirs=[];if(o.lane>0)dirs.push(-1);if(o.lane<NL-1)dirs.push(1);
if(dirs.length){o.sigDir=pick(dirs);o.sig=1.1;o.cd=(rush?1.5:3)+Math.random()*4}}
if(o.tgt!=o.lane){var dd=o.tgt-o.x,m=1.5*dt;if(Math.abs(dd)<=m){o.x=o.tgt;o.lane=o.tgt;o.sigDir=0}else o.x+=Math.sign(dd)*m}
o.z+=o.sp*dt});
cars=cars.filter(function(o){return o.z>pz-90&&o.z<pz+H/K+120});
for(var i=0;i<cars.length;i++){var o=cars[i];if(Math.abs(o.x-X)<(o.ty==1?.7:.6)&&Math.abs(o.z-pz)<(CH+o.len)/2/K-1){crash(o.rk?'Xe vượt ẩu đâm vào bạn!':o.ty==1?'Tông xe tải!':'Va chạm!');return}}}
var curveDur=6.5,warnT=0;
function crash(t){if(window.__drv&&window.__drv.god)return;st='over';cancelAnimationFrame(raf);best('drive',Math.floor(sc));buzz(150);beep(120,.4);shake=1;msg(t+' Điểm: '+Math.floor(sc));upd();btn();draw(1)}
function car(cx,cy,col,o,me){var CW=o&&o.w||30,CH=o&&o.len||54;x.save();x.translate(cx,cy);if(o&&o.ty==1){x.fillStyle='rgba(0,0,0,.25)';x.fillRect(-CW/2+3,-CH/2+4,CW,CH);x.fillStyle=col;x.fillRect(-CW/2,-CH/2+16,CW,CH-16);x.fillStyle='#374151';x.fillRect(-CW/2+2,-CH/2,CW-4,17);x.fillStyle='rgba(255,255,255,.4)';x.fillRect(-CW/2+5,-CH/2+3,CW-10,6);x.fillStyle='rgba(0,0,0,.18)';for(var q=0;q<4;q++)x.fillRect(-CW/2+3,-CH/2+24+q*16,CW-6,2);x.fillStyle='#FEF9C3';x.fillRect(-CW/2+3,-CH/2+1,5,3);x.fillRect(CW/2-8,-CH/2+1,5,3);x.fillStyle=o.brake?'#FF2D2D':'#7F1D1D';x.fillRect(-CW/2+3,CH/2-4,7,3);x.fillRect(CW/2-10,CH/2-4,7,3);x.restore();return}
x.fillStyle='rgba(0,0,0,.25)';x.fillRect(-CW/2+3,-CH/2+4,CW,CH);
x.fillStyle=col;x.beginPath();x.roundRect?x.roundRect(-CW/2,-CH/2,CW,CH,7):x.rect(-CW/2,-CH/2,CW,CH);x.fill();
x.fillStyle='rgba(255,255,255,.35)';x.fillRect(-CW/2+4,-CH/2+13,CW-8,11);x.fillStyle='rgba(0,0,0,.35)';x.fillRect(-CW/2+4,CH/2-20,CW-8,8);
x.fillStyle='#FEF9C3';x.fillRect(-CW/2+3,-CH/2+1,6,4);x.fillRect(CW/2-9,-CH/2+1,6,4);
var br=me?!gas:(o&&o.brake);x.fillStyle=br?'#FF2D2D':'#7F1D1D';x.fillRect(-CW/2+3,CH/2-5,7,4);x.fillRect(CW/2-10,CH/2-5,7,4);
if(o&&o.sig>0&&Math.floor(flash*3.5)%2==0){x.fillStyle='#FFA500';var sx2=o.sigDir<0?-CW/2-5:CW/2+1;x.beginPath();x.arc(sx2+2,-CH/2+4,3,0,7);x.arc(sx2+2,CH/2-4,3,0,7);x.fill()}
x.restore()}
var ZN=[['#14532D','#14532D','#166534'],['#52525B','#52525B','#5B5B64'],['#0284C7','#B7C77A','#0EA5E9'],['#E9C46A','#E9C46A','#E2B955']];
function zoneAt(z){return((Math.floor(z/420)%4)+4)%4}
function hsh(n){n=Math.sin(n*127.1+3.7)*43758.5453;return n-Math.floor(n)}
function scen(hw){var SP=14,z0=pz+(PY-H-50)/K,z1=pz+(PY+50)/K;
 for(var j=Math.floor(z0/SP);j<=Math.ceil(z1/SP);j++){var z=j*SP,y=PY-(z-pz)*K,zi=zoneAt(z),sh=shiftAt(y);
  for(var sd=-1;sd<=1;sd+=2){var r=hsh(j*7+sd*3),r2=hsh(j*13+sd),d=hw+24+r2*44,cx=W/2+sh+sd*d;
   if(r<.3)continue;
   if(zi==0){x.fillStyle='#0F3D21';x.beginPath();x.arc(cx,y,8+r*7,0,7);x.fill();x.fillStyle='#1B6B3A';x.beginPath();x.arc(cx-2,y-2,5+r*4,0,7);x.fill();if(r>.9){x.fillStyle='#FDE047';x.fillRect(cx+6,y+6,4,4)}}
   else if(zi==1){var bw=26+r*16,bh=34+r2*26,cols=['#94A3B8','#A8A29E','#9CA3AF','#CBD5E1'];x.fillStyle=cols[Math.floor(r2*4)];x.fillRect(cx-bw/2+sd*8,y-bh/2,bw,bh);x.fillStyle='rgba(250,240,160,.85)';for(var wy=-bh/2+5;wy<bh/2-5;wy+=9)for(var wx=-bw/2+5;wx<bw/2-5;wx+=9)x.fillRect(cx+sd*8+wx,y+wy,4,5);
    if(j%2==0){x.fillStyle='#E5E7EB';x.fillRect(W/2+sh+sd*(hw+12)-1,y-2,2,10);x.fillStyle='#FDE047';x.beginPath();x.arc(W/2+sh+sd*(hw+12),y-3,3,0,7);x.fill()}}
   else if(zi==2){if(sd<0){x.strokeStyle='rgba(255,255,255,.55)';x.lineWidth=2;x.beginPath();x.moveTo(cx-14,y);x.quadraticCurveTo(cx-7,y-4,cx,y);x.quadraticCurveTo(cx+7,y+4,cx+14,y);x.stroke();if(r>.93){x.fillStyle='#fff';x.beginPath();x.moveTo(cx,y-16);x.lineTo(cx+10,y+4);x.lineTo(cx-10,y+4);x.closePath();x.fill();x.fillStyle='#7C4A1E';x.fillRect(cx-1,y-18,2,24)}}else{x.fillStyle='#8B5A2B';x.fillRect(cx-1.5,y-2,3,14);x.fillStyle='#16A34A';for(var lf=0;lf<5;lf++){var an=lf*1.26;x.beginPath();x.ellipse(cx+Math.cos(an)*8,y-4+Math.sin(an)*5,8,3,an,0,7);x.fill()}}}
   else{if(r>.7){x.fillStyle='#16A34A';x.fillRect(cx-3,y-12,6,24);x.fillRect(cx-10,y-4,7,4);x.fillRect(cx-10,y-10,4,8);x.fillRect(cx+3,y-2,7,4);x.fillRect(cx+6,y-8,4,8)}else{x.fillStyle='#A8864A';x.beginPath();x.ellipse(cx,y,10,6,0,0,7);x.fill();x.fillStyle='#C9A566';x.beginPath();x.ellipse(cx-2,y-2,6,3,0,0,7);x.fill()}}}
  if(j%19==0){var sx=W/2+sh+hw+14;x.fillStyle='#1D4ED8';x.fillRect(sx-9,y-8,18,12);x.fillStyle='#fff';x.font='bold 8px sans-serif';x.textAlign='center';x.fillText('60',sx,y+1);x.fillStyle='#6B7280';x.fillRect(sx-1,y+4,2,10)}}}
function draw(cr){flash=performance.now()/1000;x.save();if(shake&&cr)x.translate((Math.random()-.5)*8,(Math.random()-.5)*8);
x.fillStyle=rush?'#3F3F46':'#14532D';x.fillRect(0,0,W,H);
var rw=RL*NL,hw=rw/2;
for(var y=0;y<H;y+=6){var sh=shiftAt(y),cx=W/2+sh;var zi=zoneAt(pz+(PY-y)/K),zc=ZN[zi];
 x.fillStyle=rush?'#3F3F46':zc[0];x.fillRect(0,y,cx-hw-8,6);x.fillStyle=rush?'#3F3F46':zc[1];x.fillRect(cx+hw+8,y,W,6);
 x.fillStyle=rush?'#4B5563':zc[2];if((((y-pz*K)%48)+48)%48<24){x.fillRect(0,y,cx-hw-8,6);x.fillRect(cx+hw+8,y,W,6)}
 x.fillStyle='#374151';x.fillRect(cx-hw,y,rw,6);x.fillStyle=(Math.floor((y-pz*K)/30)%2)?'#F8FAFC':'#DC2626';x.fillRect(cx-hw-5,y,5,6);x.fillRect(cx+hw,y,5,6);
 for(var l=1;l<NL;l++){if(Math.floor((((y-pz*K)%60)+60)%60/30)==0){x.fillStyle='#F3F4F6';x.fillRect(cx-hw+l*RL-1.5,y,3,6)}}}
scen(hw);
cars.forEach(function(o){var cy=PY-(o.z-pz)*K;if(cy>-100&&cy<H+100)car(X0+o.x*RL+shiftAt(cy),cy,o.col,o);
 if(o.rk&&cy>H-30&&cy<H+230&&Math.floor(flash*5)%2==0){var wx=X0+o.x*RL+shiftAt(H-24);x.fillStyle='rgba(250,204,21,.95)';x.beginPath();x.moveTo(wx,H-52);x.lineTo(wx+18,H-18);x.lineTo(wx-18,H-18);x.closePath();x.fill();x.fillStyle='#111';x.font='bold 20px sans-serif';x.textAlign='center';x.fillText('!',wx,H-24)}});
if(ps>38){x.strokeStyle='rgba(255,255,255,.28)';x.lineWidth=2;for(var si=0;si<9;si++){var sx=(si*41+7)%W,sy=(((si*97+pz*K*2.2)%H)+H)%H;if(sx>W/2-hw-4&&sx<W/2+hw+4)continue;x.beginPath();x.moveTo(sx,sy);x.lineTo(sx,sy+16+ps/3);x.stroke()}}
car(X0+(px+drift)*RL,PY,'#F26B1D',null,1);
// biển báo cua
if(warnT>0||curveT>0){x.fillStyle='rgba(250,204,21,.95)';x.beginPath();x.moveTo(W/2,48);x.lineTo(W/2+34,100);x.lineTo(W/2-34,100);x.closePath();x.fill();x.fillStyle='#111';x.font='bold 30px sans-serif';x.textAlign='center';x.fillText(curveDir<0?'⬅':'➡',W/2,92)}
x.restore();
x.fillStyle='rgba(0,0,0,.55)';x.fillRect(8,8,110,24);x.fillStyle='#fff';x.font='bold 14px sans-serif';x.textAlign='left';x.fillText(Math.round(ps*3.6)+' km/h',16,25);
if(bannerT>0&&banner){x.fillStyle=rush?'rgba(220,38,38,.9)':'rgba(15,23,42,.8)';var tw=Math.min(W-20,x.measureText(banner).width+40);x.font='bold 15px sans-serif';tw=Math.min(W-16,x.measureText(banner).width+36);x.fillRect(W/2-tw/2,H-70,tw,34);x.fillStyle='#fff';x.textAlign='center';x.fillText(banner,W/2,H-48)}
if(st=='over'){x.fillStyle='rgba(0,0,0,.45)';x.fillRect(0,0,W,H)}}
function loop(t){if(st!='run')return;var dt=Math.min(.05,(t-last)/1000||0);last=t;step(dt);if(st=='run'){draw();upd();raf=requestAnimationFrame(loop)}}
function go(){st='run';msg('');btn();last=performance.now();raf=requestAnimationFrame(loop)}
function pause(){if(st=='run'){st='pause';cancelAnimationFrame(raf);gas=0;fingers={};msg('Đang tạm dừng');btn()}}
function mv(d){if(st!='run')return;var n=Math.max(0,Math.min(NL-1,pl+d));if(n!=pl){pl=n;beep(520,.05);buzz(8)}}
function gasSet(){gas=Object.keys(fingers).length>0?1:0}
function hold(id,fn){var e=ge(id);e.addEventListener('pointerdown',function(ev){ev.preventDefault();try{e.setPointerCapture(ev.pointerId)}catch(z){}fingers['b'+id+ev.pointerId]={ax:ev.clientX};gasSet()});e.addEventListener('pointermove',function(ev){var f=fingers['b'+id+ev.pointerId];if(!f)return;var thr=e.getBoundingClientRect().width*.12,dx=ev.clientX-f.ax;while(dx>thr){mv(1);f.ax+=thr;dx-=thr}while(dx<-thr){mv(-1);f.ax-=thr;dx+=thr}});['pointerup','pointercancel','pointerleave'].forEach(function(n){e.addEventListener(n,function(ev){delete fingers['b'+id+ev.pointerId];gasSet()})})}
hold('dg');

c.addEventListener('pointerdown',function(e){e.preventDefault();try{c.setPointerCapture(e.pointerId)}catch(z){}fingers[e.pointerId]={ax:e.clientX};gasSet();if(st=='ready')go()});
c.addEventListener('pointermove',function(e){var f=fingers[e.pointerId];if(!f||f.ax==null)return;var thr=c.getBoundingClientRect().width*.085,dx=e.clientX-f.ax;
 while(dx>thr){mv(1);f.ax+=thr;dx-=thr}while(dx<-thr){mv(-1);f.ax-=thr;dx+=thr}});
['pointerup','pointercancel'].forEach(function(n){c.addEventListener(n,function(e){delete fingers[e.pointerId];gasSet()})});
ge('go').onclick=function(){if(st=='ready')go();else if(st=='over'){init();go()}else if(st=='run')pause();else if(st=='pause')go()};
swm=null;ta();
function key(e){if(e.type=='keydown'){if(e.key=='ArrowLeft')mv(-1);else if(e.key=='ArrowRight')mv(1)}if(e.key=='ArrowUp'){if(e.type=='keydown')fingers.k={};else delete fingers.k;gasSet()}}
document.addEventListener('keydown',key);document.addEventListener('keyup',key);
function vis(){if(document.hidden)pause()}document.addEventListener('visibilitychange',vis);window.addEventListener('blur',pause);
stop=function(){cancelAnimationFrame(raf);st='x';document.removeEventListener('visibilitychange',vis);window.removeEventListener('blur',pause);document.removeEventListener('keydown',key);document.removeEventListener('keyup',key)};
window.__drv={ff:function(sec){var n=Math.round(sec/.033);for(var i=0;i<n&&st=='run';i++)step(.033);draw()},info:function(){return{t0:t0,rush:rush,curve:curve,st:st,warn:warnT}},god:false};
lanesUI();init()};

window.tauSetTab=function(t){TAB=t;try{localStorage.setItem('tau_gtab',t)}catch(e){}menu()};

/* ================= KHO TRÒ CHƠI MỞ RỘNG ================= */
function sc(t){var e=ge('sc');if(e)e.textContent=t}
function endTimer(f){stop=f}

/* ---- Dò mìn ---- */
G.mines=function(){
var LV={D:{n:'Dễ',c:8,r:10,m:9},V:{n:'Vừa',c:9,r:12,m:16},K:{n:'Khó',c:10,r:14,m:28}},lv='D',flag=false;
frame('','<div class="lvs" id="lv"></div><div class="chp" id="fl"></div><div id="bd" style="display:grid;gap:3px;max-width:400px;margin:8px auto"></div><div class="msg" id="m"></div>');
var B,R,Cc,M,open,left,over,first;
function lvb(){var e=ge('lv');e.innerHTML='';Object.keys(LV).forEach(function(k){var b=document.createElement('button');b.textContent=LV[k].n;b.className=k==lv?'on':'';b.onclick=function(){lv=k;init()};e.appendChild(b)});var f=ge('fl');f.innerHTML='';var a=document.createElement('button');a.className='b w'+(!flag?' on':'');a.textContent='⛏ Mở ô';a.onclick=function(){flag=false;lvb()};var b2=document.createElement('button');b2.className='b w'+(flag?' on':'');b2.textContent='🚩 Cắm cờ';b2.onclick=function(){flag=true;lvb()};f.appendChild(a);f.appendChild(b2)}
function nb(i,j,fn){for(var a=-1;a<=1;a++)for(var b=-1;b<=1;b++){if(!a&&!b)continue;var y=i+a,x=j+b;if(y>=0&&x>=0&&y<R&&x<Cc)fn(y,x)}}
function place(si,sj){var n=0;while(n<M){var i=Math.floor(Math.random()*R),j=Math.floor(Math.random()*Cc);if(B[i][j].m||(Math.abs(i-si)<2&&Math.abs(j-sj)<2))continue;B[i][j].m=1;n++}
 for(var i=0;i<R;i++)for(var j=0;j<Cc;j++){var c=0;nb(i,j,function(y,x){if(B[y][x].m)c++});B[i][j].n=c}}
function reveal(i,j){var q=[[i,j]];while(q.length){var p=q.pop(),c=B[p[0]][p[1]];if(c.o||c.f)continue;c.o=1;open++;if(!c.n&&!c.m)nb(p[0],p[1],function(y,x){if(!B[y][x].o)q.push([y,x])})}}
var COL=['','#2563EB','#16A34A','#DC2626','#7C3AED','#B45309','#0891B2','#111','#6B7280'];
function draw(){var g=ge('bd');g.style.gridTemplateColumns='repeat('+Cc+',1fr)';var h='';
 for(var i=0;i<R;i++)for(var j=0;j<Cc;j++){var c=B[i][j],t='',bg='#F4EAE2',col='#111';
  if(c.o){bg='#FFFDF9';if(c.m){t='💣';bg='#FECACA'}else if(c.n){t=c.n;col=COL[c.n]}}else if(c.f)t='🚩';else if(over&&c.m){t='💣'}
  h+='<button data-i="'+i+'" data-j="'+j+'" style="aspect-ratio:1;border:0!important;border-radius:8px;background:'+bg+'!important;color:'+col+'!important;font-weight:800;font-size:16px;padding:0;box-shadow:'+(c.o?'none':'inset 0 -2px 0 rgba(0,0,0,.12)')+'">'+t+'</button>'}
 g.innerHTML=h;g.querySelectorAll('button').forEach(function(b){var i=+b.dataset.i,j=+b.dataset.j,tm=0,lp=0;
  b.addEventListener('pointerdown',function(){lp=0;tm=setTimeout(function(){lp=1;tapC(i,j,true)},420)});
  ['pointerup','pointerleave','pointercancel'].forEach(function(n){b.addEventListener(n,function(){clearTimeout(tm)})});
  b.addEventListener('click',function(){if(lp){lp=0;return}tapC(i,j,flag)})});
 var fc=0;B.forEach(function(r){r.forEach(function(c){if(c.f)fc++})});sc('Mìn còn '+(M-fc))}
function tapC(i,j,fl){if(over)return;var c=B[i][j];
 if(fl){if(!c.o){c.f=!c.f;buzz(10);beep(300,.04)}draw();return}
 if(c.f||c.o)return;if(first){place(i,j);first=false}
 if(c.m){over=true;B.forEach(function(r){r.forEach(function(x){if(x.m)x.o=1})});draw();ge('m').textContent='Nổ mìn rồi 💥 Chơi lại nhé.';buzz(150);beep(120,.4);return}
 reveal(i,j);draw();buzz(8);beep(520,.04);
 if(open==R*Cc-M){over=true;best('mines'+lv,1);ge('m').textContent='Gỡ hết mìn! 🎉';beep(880,.3)}}
function init(){var L=LV[lv];R=L.r;Cc=L.c;M=L.m;B=[];for(var i=0;i<R;i++){B.push([]);for(var j=0;j<Cc;j++)B[i].push({m:0,n:0,o:0,f:0})}open=0;over=false;first=true;ge('m').textContent='Chạm để mở ô. Giữ lâu hoặc bật 🚩 để cắm cờ.';lvb();draw()}
init()};

/* ---- Nhớ dãy màu ---- */
G.seq=function(){
frame('','<div id="pd" style="display:grid;grid-template-columns:1fr 1fr;gap:10px;max-width:340px;margin:10px auto"></div><div class="msg" id="m"></div><button class="b" id="go" style="width:100%;margin-top:6px">▶ Bắt đầu</button>');
var cols=['#F87171','#60A5FA','#FACC15','#4ADE80'],fr=[330,415,495,620],pads=[],seq=[],pos=0,busy=true,tm=[];
var pd=ge('pd');for(var i=0;i<4;i++){(function(i){var b=document.createElement('button');b.style.cssText='aspect-ratio:1;border:0!important;border-radius:22px;background:'+cols[i]+'!important;opacity:.55;transition:opacity .1s';b.onclick=function(){press(i)};pd.appendChild(b);pads.push(b)})(i)}
function lit(i,ms){pads[i].style.opacity=1;pads[i].style.transform='scale(.96)';beep(fr[i],ms/1000);setTimeout(function(){pads[i].style.opacity=.55;pads[i].style.transform=''},ms)}
function play(){busy=true;pos=0;ge('m').textContent='Nhìn kỹ…';var sp=Math.max(280,560-seq.length*22);seq.forEach(function(s,k){tm.push(setTimeout(function(){lit(s,sp*.7)},500+k*sp))});tm.push(setTimeout(function(){busy=false;ge('m').textContent='Đến lượt bạn'},500+seq.length*sp))}
function add(){seq.push(Math.floor(Math.random()*4));sc('Vòng '+seq.length+' · Kỷ lục '+best('seq'));play()}
function press(i){if(busy)return;lit(i,160);buzz(10);if(seq[pos]!=i){busy=true;best('seq',seq.length-1);ge('m').textContent='Sai rồi! Bạn nhớ được '+(seq.length-1)+' bước.';buzz(150);ge('go').textContent='↻ Chơi lại';return}
 pos++;if(pos==seq.length){busy=true;tm.push(setTimeout(add,700))}}
ge('go').onclick=function(){tm.forEach(clearTimeout);seq=[];ge('go').textContent='↻ Làm lại';add()};
sc('Kỷ lục '+best('seq'));stop=function(){tm.forEach(clearTimeout)}};

/* ---- Đập chuột chũi ---- */
G.mole=function(){
frame('','<div id="hl" style="display:grid;grid-template-columns:repeat(3,1fr);gap:10px;max-width:340px;margin:10px auto"></div><div class="msg" id="m"></div><button class="b" id="go" style="width:100%;margin-top:6px">▶ Bắt đầu (30 giây)</button>');
var H=[],up=[],score=0,left=0,run=false,iv=0,sp=0;
var hl=ge('hl');for(var i=0;i<9;i++){(function(i){var b=document.createElement('button');b.style.cssText='aspect-ratio:1;border:0!important;border-radius:50%;background:radial-gradient(#7C4A1E 55%,#5B3515)!important;font-size:42px;padding:0;overflow:hidden';b.onclick=function(){hit(i)};hl.appendChild(b);H.push(b)})(i)}
function show(i,e){H[i].textContent=e}
function hit(i){if(!run||!up[i])return;var t=up[i];up[i]=null;clearTimeout(t.t);if(t.bad){score=Math.max(0,score-3);beep(160,.15);buzz(60);show(i,'💥')}else{score++;beep(660,.05);buzz(10);show(i,'✨')}setTimeout(function(){show(i,'')},160);sc('Điểm '+score)}
function pop(){if(!run)return;var free=[];for(var i=0;i<9;i++)if(!up[i]&&!H[i].textContent)free.push(i);if(!free.length)return;var i=pick(free),bad=Math.random()<.18;up[i]={bad:bad};show(i,bad?'💣':'🐹');var d=Math.max(480,950-score*12);up[i].t=setTimeout(function(){up[i]=null;show(i,'')},d)}
function end(){run=false;clearInterval(iv);clearInterval(sp);best('mole',score);for(var i=0;i<9;i++){up[i]=null;show(i,'')}ge('m').textContent='Hết giờ! '+score+' điểm · Kỷ lục '+best('mole');ge('go').textContent='↻ Chơi lại'}
ge('go').onclick=function(){if(run)return;score=0;left=30;run=true;ge('m').textContent='Đập 🐹, tránh 💣 (trừ 3 điểm)';sc('Điểm 0');iv=setInterval(function(){left--;ge('m').textContent='Còn '+left+' giây · tránh 💣';if(left<=0)end()},1000);sp=setInterval(pop,520)};
sc('Kỷ lục '+best('mole'));stop=function(){run=false;clearInterval(iv);clearInterval(sp)}};

/* ---- Tính nhanh ---- */
G.mathq=function(){
frame('','<div id="q" style="font-size:40px;font-weight:800;text-align:center;margin:18px 0 12px;min-height:56px"></div><div id="an" style="display:grid;grid-template-columns:1fr 1fr;gap:10px;max-width:340px;margin:0 auto"></div><div class="msg" id="m"></div><button class="b" id="go" style="width:100%;margin-top:6px">▶ Bắt đầu (60 giây)</button>');
var score=0,left=0,run=false,iv=0,ans=0,streak=0;
function gen(){var lv=Math.min(4,Math.floor(score/6)),a,b,op,r;var ops=['+','-','×'];op=lv==0?pick(['+','-']):pick(ops);
 if(op=='+'){a=5+Math.floor(Math.random()*(20+lv*30));b=5+Math.floor(Math.random()*(20+lv*30));r=a+b}
 else if(op=='-'){a=10+Math.floor(Math.random()*(30+lv*40));b=1+Math.floor(Math.random()*a);r=a-b}
 else{a=2+Math.floor(Math.random()*(8+lv*2));b=2+Math.floor(Math.random()*(8+lv*2));r=a*b}
 ans=r;ge('q').textContent=a+' '+op+' '+b+' = ?';var set={};set[r]=1;var opts=[r];while(opts.length<4){var d=Math.floor(Math.random()*9)-4;var v=r+d+(Math.random()<.3?10:0);if(v<0||set[v]||v==r)continue;set[v]=1;opts.push(v)}
 opts.sort(function(){return Math.random()-.5});var an=ge('an');an.innerHTML='';opts.forEach(function(v){var b=document.createElement('button');b.className='b w';b.style.cssText='padding:18px 0;font-size:22px';b.textContent=v;b.onclick=function(){pickA(v)};an.appendChild(b)})}
function pickA(v){if(!run)return;if(v==ans){score++;streak++;beep(600+streak*20,.06);buzz(8)}else{streak=0;left=Math.max(0,left-3);beep(160,.15);buzz(60)}sc('Điểm '+score);gen()}
function end(){run=false;clearInterval(iv);best('mathq',score);ge('m').textContent='Hết giờ! '+score+' điểm · Kỷ lục '+best('mathq');ge('go').textContent='↻ Chơi lại';ge('an').innerHTML=''}
ge('go').onclick=function(){if(run)return;score=0;streak=0;left=60;run=true;sc('Điểm 0');ge('m').textContent='Sai bị trừ 3 giây';gen();iv=setInterval(function(){left--;ge('m').textContent='Còn '+left+' giây · sai trừ 3 giây';if(left<=0)end()},1000)};
sc('Kỷ lục '+best('mathq'));stop=function(){run=false;clearInterval(iv)}};

/* ---- Nối 4 ---- */
G.c4=function(){
var C=7,R=6,B,turn,over,lv='V',DEP={D:1,V:3,K:5};
frame('','<div class="lvs" id="lv"></div><div id="bd" style="display:grid;grid-template-columns:repeat(7,1fr);gap:4px;max-width:360px;margin:8px auto;background:#2563EB;padding:8px;border-radius:16px"></div><div class="msg" id="m"></div><button class="b" id="nw" style="width:100%;margin-top:6px">🔄 Ván mới</button>');
function lvb(){var e=ge('lv');e.innerHTML='';['D','V','K'].forEach(function(k){var b=document.createElement('button');b.textContent={D:'Dễ',V:'Vừa',K:'Khó'}[k];b.className=k==lv?'on':'';b.onclick=function(){lv=k;init()};e.appendChild(b)})}
function drop(b,c,p){for(var r=R-1;r>=0;r--)if(!b[r][c]){b[r][c]=p;return r}return -1}
function win(b,p){for(var r=0;r<R;r++)for(var c=0;c<C;c++){if(b[r][c]!=p)continue;var D=[[0,1],[1,0],[1,1],[1,-1]];for(var k=0;k<4;k++){var n=1;while(n<4){var y=r+D[k][0]*n,x=c+D[k][1]*n;if(y<0||x<0||y>=R||x>=C||b[y][x]!=p)break;n++}if(n==4)return true}}return false}
function full(b){return b[0].every(function(v){return v})}
function score(b){var s=0,mid=3;for(var r=0;r<R;r++){if(b[r][mid]==2)s+=3;if(b[r][mid]==1)s-=3}
 function win4(a){var c2=0,c1=0;a.forEach(function(v){if(v==2)c2++;if(v==1)c1++});if(c1&&c2)return 0;if(c2==3)return 5;if(c2==2)return 2;if(c1==3)return -6;if(c1==2)return -2;return 0}
 var D=[[0,1],[1,0],[1,1],[1,-1]];for(var r=0;r<R;r++)for(var c=0;c<C;c++)for(var k=0;k<4;k++){var a=[],ok=true;for(var n=0;n<4;n++){var y=r+D[k][0]*n,x=c+D[k][1]*n;if(y<0||x<0||y>=R||x>=C){ok=false;break}a.push(b[y][x])}if(ok)s+=win4(a)}return s}
function mm(b,d,al,be,max){if(win(b,2))return 1000+d;if(win(b,1))return -1000-d;if(d==0||full(b))return score(b);var order=[3,2,4,1,5,0,6];
 if(max){var v=-1e9;for(var i=0;i<7;i++){var c=order[i];if(b[0][c])continue;var r=drop(b,c,2);v=Math.max(v,mm(b,d-1,al,be,false));b[r][c]=0;al=Math.max(al,v);if(al>=be)break}return v}
 else{var v2=1e9;for(var i2=0;i2<7;i2++){var c2=order[i2];if(b[0][c2])continue;var r2=drop(b,c2,1);v2=Math.min(v2,mm(b,d-1,al,be,true));b[r2][c2]=0;be=Math.min(be,v2);if(al>=be)break}return v2}}
function aiMove(){var best_=-1e9,bc=3,cs=[];for(var c=0;c<C;c++){if(B[0][c])continue;var r=drop(B,c,2);var v=mm(B,DEP[lv],-1e9,1e9,false)+Math.random()*(lv=='D'?6:.5);B[r][c]=0;if(v>best_){best_=v;bc=c}}return bc}
function draw(){var h='';for(var r=0;r<R;r++)for(var c=0;c<C;c++){var v=B[r][c];h+='<button data-c="'+c+'" style="aspect-ratio:1;border:0!important;border-radius:50%;padding:0;background:'+(v==1?'#FACC15':v==2?'#EF4444':'#DBEAFE')+'!important"></button>'}
 var g=ge('bd');g.innerHTML=h;g.querySelectorAll('button').forEach(function(b){b.onclick=function(){play(+b.dataset.c)}})}
function play(c){if(over||turn!=1||B[0][c])return;drop(B,c,1);beep(500,.05);buzz(8);draw();if(win(B,1)){over=true;best('c4'+lv,1);ge('m').textContent='Bạn thắng! 🎉';return}if(full(B)){over=true;ge('m').textContent='Hòa';return}
 turn=2;ge('m').textContent='Máy đang nghĩ…';setTimeout(function(){var m=aiMove();drop(B,m,2);beep(380,.05);draw();if(win(B,2)){over=true;ge('m').textContent='Máy thắng 🤖';return}if(full(B)){over=true;ge('m').textContent='Hòa';return}turn=1;ge('m').textContent='Đến lượt bạn (vàng)'},120)}
function init(){B=[];for(var r=0;r<R;r++)B.push([0,0,0,0,0,0,0]);turn=1;over=false;lvb();draw();ge('m').textContent='Bạn đi trước (vàng). Chạm cột để thả quân.';sc('Thắng: '+best('c4'+lv))}
ge('nw').onclick=init;init()};

/* ---- Bóng bay ---- */
G.fly=function(){
frame('','<canvas id="c" width="360" height="520" style="touch-action:none;width:100%;max-width:400px;margin:0 auto;display:block;border-radius:14px;background:linear-gradient(#BFE3FF,#FFF1E0)"></canvas><div class="msg" id="m">Chạm để bóng bay lên, thả ra bóng sẽ rơi. Luồn qua khe giữa các thanh.</div><button class="b" id="go" style="width:100%;margin-top:6px">▶ Bắt đầu</button>');
var c=ge('c'),x=c.getContext('2d'),W=360,H=520,by,vy,bars,sc_,st='ready',raf,last,t=0,cl=[];
function init(){by=240;vy=0;bars=[];sc_=0;t=0;st='ready';cl=[];for(var i=0;i<4;i++)cl.push({x:Math.random()*W,y:40+Math.random()*400,s:.2+Math.random()*.4});draw()}
function addBar(){var gap=150-Math.min(40,sc_*2),gy=90+Math.random()*(H-180-gap);bars.push({x:W+20,gy:gy,gap:gap,ok:0,w:46})}
function step(dt){t+=dt;if(bars.length==0||bars[bars.length-1].x<W-210)addBar();var sp=120+Math.min(80,sc_*3);vy+=(hold?-520:420)*dt;vy=Math.max(-190,Math.min(240,vy));by+=vy*dt;
 bars.forEach(function(b){b.x-=sp*dt;if(!b.ok&&b.x+b.w<110){b.ok=1;sc_++;beep(700,.05);sc('Điểm '+sc_+' · Kỷ lục '+best('fly'))}if(b.x<138&&b.x+b.w>82){if(by-16<b.gy||by+16>b.gy+b.gap)die()}});
 bars=bars.filter(function(b){return b.x>-60});if(by<8||by>H-8)die();cl.forEach(function(q){q.x-=q.s*30*dt;if(q.x<-60)q.x=W+40})}
function die(){if(st!='run')return;st='over';best('fly',sc_);beep(140,.4);buzz(120);ge('m').textContent='Bóng chạm rồi! '+sc_+' điểm.';ge('go').textContent='↻ Chơi lại'}
function draw(){x.clearRect(0,0,W,H);x.fillStyle='rgba(255,255,255,.8)';cl.forEach(function(q){x.beginPath();x.arc(q.x,q.y,22,0,7);x.arc(q.x+22,q.y+4,16,0,7);x.arc(q.x-20,q.y+6,14,0,7);x.fill()});
 bars.forEach(function(b){x.fillStyle='#F26B1D';x.fillRect(b.x,0,b.w,b.gy);x.fillRect(b.x,b.gy+b.gap,b.w,H);x.fillStyle='#C94D12';x.fillRect(b.x-4,b.gy-14,b.w+8,14);x.fillRect(b.x-4,b.gy+b.gap,b.w+8,14)});
 x.strokeStyle='#6B7280';x.lineWidth=1.5;x.beginPath();x.moveTo(110,by+16);x.quadraticCurveTo(100,by+40,110,by+60);x.stroke();
 x.fillStyle='#EF4444';x.beginPath();x.ellipse(110,by,16,19,0,0,7);x.fill();x.fillStyle='rgba(255,255,255,.5)';x.beginPath();x.ellipse(104,by-6,4,6,0,0,7);x.fill()}
var hold=false;function loop(ts){if(st!='run')return;var dt=Math.min(.04,(ts-last)/1000||0);last=ts;step(dt);draw();raf=requestAnimationFrame(loop)}
function go(){if(st=='over'){init()}st='run';ge('m').textContent='';ge('go').textContent='⏸ Tạm dừng';last=performance.now();raf=requestAnimationFrame(loop)}
function down(e){e.preventDefault();hold=true;if(st=='ready')go()}function up(){hold=false}
c.addEventListener('pointerdown',down);['pointerup','pointercancel','pointerleave'].forEach(function(n){c.addEventListener(n,up)});
ge('go').onclick=function(){if(st=='run'){st='pause';cancelAnimationFrame(raf);ge('go').textContent='▶ Tiếp tục'}else go()};
sc('Kỷ lục '+best('fly'));stop=function(){cancelAnimationFrame(raf);st='x'};init()};

/* ---- Đố chữ tiếng Anh ---- */
var WORDS=[['apple','quả táo'],['house','ngôi nhà'],['water','nước'],['school','trường học'],['friend','bạn bè'],['happy','vui vẻ'],['family','gia đình'],['teacher','giáo viên'],['window','cửa sổ'],['yellow','màu vàng'],['animal','động vật'],['kitchen','nhà bếp'],['library','thư viện'],['mountain','ngọn núi'],['weather','thời tiết'],['holiday','kỳ nghỉ'],['hospital','bệnh viện'],['computer','máy tính'],['breakfast','bữa sáng'],['umbrella','cái ô'],['butterfly','con bướm'],['vegetable','rau củ'],['journey','chuyến đi'],['knowledge','kiến thức'],['important','quan trọng'],['beautiful','xinh đẹp'],['different','khác biệt'],['difficult','khó khăn'],['exercise','bài tập, tập thể dục'],['language','ngôn ngữ'],['question','câu hỏi'],['science','khoa học'],['history','lịch sử'],['culture','văn hoá'],['environment','môi trường'],['government','chính phủ'],['opportunity','cơ hội'],['experience','kinh nghiệm'],['available','có sẵn'],['comfortable','thoải mái'],['dangerous','nguy hiểm'],['delicious','ngon'],['education','giáo dục'],['festival','lễ hội'],['grateful','biết ơn'],['honest','trung thực'],['imagine','tưởng tượng'],['neighbour','hàng xóm'],['promise','lời hứa'],['remember','nhớ'],['succeed','thành công'],['tomorrow','ngày mai'],['understand','hiểu'],['volunteer','tình nguyện viên'],['wonderful','tuyệt vời'],['ocean','đại dương'],['planet','hành tinh'],['rainbow','cầu vồng'],['garden','khu vườn'],['bicycle','xe đạp']];
G.wordg=function(){
frame('','<div id="hint" style="text-align:center;font-size:15px;color:#6B7280;margin:6px 0">Nghĩa: …</div><div id="wd" style="text-align:center;font-size:34px;font-weight:800;letter-spacing:6px;margin:14px 0"></div><div id="lives" style="text-align:center;font-size:20px"></div><div id="kb" style="display:grid;grid-template-columns:repeat(9,1fr);gap:5px;max-width:400px;margin:10px auto"></div><div class="msg" id="m"></div><button class="b" id="go" style="width:100%;margin-top:6px">⏭ Từ khác</button>');
var w,vi,got,miss,over,streak=0;
function draw(){ge('wd').textContent=w.split('').map(function(c){return got[c]?c.toUpperCase():'_'}).join(' ');ge('lives').textContent='❤️'.repeat(7-miss)+'🖤'.repeat(miss);ge('hint').textContent='Nghĩa: '+vi+' · '+w.length+' chữ';
 var h='';'abcdefghijklmnopqrstuvwxyz'.split('').forEach(function(c){var u=got[c]||bad[c];h+='<button data-c="'+c+'" '+(u||over?'disabled':'')+' style="padding:10px 0;border:0!important;border-radius:9px;font-weight:700;background:'+(got[c]?'#BBF7D0':bad[c]?'#FECACA':'#F4EAE2')+'!important;color:#33251D!important">'+c.toUpperCase()+'</button>'});ge('kb').innerHTML=h;ge('kb').querySelectorAll('button').forEach(function(b){b.onclick=function(){g(b.dataset.c)}})}
var bad={};
function g(c){if(over)return;if(w.indexOf(c)>=0){got[c]=1;beep(600,.05);buzz(8)}else{bad[c]=1;miss++;beep(200,.1);buzz(30)}
 if(w.split('').every(function(ch){return got[ch]})){over=true;streak++;best('wordg',streak);ge('m').textContent='Đúng rồi: '+w+' 🎉 Chuỗi '+streak;sc('Chuỗi '+streak+' · Kỷ lục '+best('wordg'))}
 else if(miss>=7){over=true;streak=0;ge('m').textContent='Hết lượt. Đáp án: '+w;sc('Chuỗi 0 · Kỷ lục '+best('wordg'))}draw()}
function init(){var p=pick(WORDS);w=p[0];vi=p[1];got={};bad={};miss=0;over=false;ge('m').textContent='Đoán từng chữ cái. Sai 7 lần là thua.';draw()}
ge('go').onclick=init;sc('Chuỗi 0 · Kỷ lục '+best('wordg'));init()};

/* ---- Phản xạ ---- */
G.react=function(){
frame('','<div id="pad" style="height:260px;border-radius:22px;display:flex;align-items:center;justify-content:center;font-size:24px;font-weight:800;color:#fff;background:#EF4444;margin:10px 0;user-select:none;touch-action:manipulation">Chạm để bắt đầu</div><div class="msg" id="m"></div>');
var st='idle',tm=0,t0=0,res=[];var pad=ge('pad');
function setP(c,t){pad.style.background=c;pad.textContent=t}
pad.onclick=function(){
 if(st=='idle'||st=='done'){st='wait';setP('#F59E0B','Chờ màu xanh…');tm=setTimeout(function(){st='go';t0=performance.now();setP('#22C55E','BẤM NGAY!');beep(700,.08)},1200+Math.random()*2800)}
 else if(st=='wait'){clearTimeout(tm);st='idle';setP('#EF4444','Bấm sớm quá! Chạm để thử lại');buzz(80)}
 else if(st=='go'){var ms=Math.round(performance.now()-t0);st='done';res.push(ms);var bst=best('react_inv',Math.max(0,2000-ms));setP('#3B82F6',ms+' ms');var avg=Math.round(res.slice(-5).reduce(function(a,b){return a+b},0)/Math.min(5,res.length));ge('m').textContent='Trung bình 5 lần: '+avg+' ms · Nhanh nhất: '+(2000-bst)+' ms. Chạm để thử tiếp.';sc('Nhanh nhất '+(2000-bst)+' ms');beep(520,.06)}};
sc(best('react_inv')?'Nhanh nhất '+(2000-best('react_inv'))+' ms':'');stop=function(){clearTimeout(tm)}};

GAMES.push(['mines','💣','Dò mìn',function(){return'Dễ · Vừa · Khó'},'#E2E8F0'],
 ['seq','🎵','Nhớ dãy màu',function(){return'Kỷ lục '+best('seq')+' bước'},'#FDE8F3'],
 ['mole','🐹','Đập chuột chũi',function(){return'Kỷ lục '+best('mole')},'#FBE7C6'],
 ['mathq','➕','Tính nhanh',function(){return'Kỷ lục '+best('mathq')},'#DDF3E0'],
 ['c4','🔴','Nối 4',function(){return'Đấu máy, 3 mức'},'#DBEAFE'],
 ['fly','🎈','Bóng bay',function(){return'Kỷ lục '+best('fly')},'#FFE4E6'],
 ['wordg','🔤','Đố chữ tiếng Anh',function(){return'Chuỗi '+best('wordg')},'#EDE9FE'],
 ['react','⚡','Thử phản xạ',function(){return best('react_inv')?'Nhanh nhất '+(2000-best('react_inv'))+' ms':'Bạn nhanh cỡ nào?'},'#FEF9C3']);


/* ================= THỜI GIAN CHƠI ================= */
var curG=null,glimExtra=0,glimBox=null;
function tkey(d){d=d||new Date();return d.getFullYear()+('0'+(d.getMonth()+1)).slice(-2)+('0'+d.getDate()).slice(-2)}
function gt(){try{return JSON.parse(localStorage.getItem('tau_gtime')||'{}')}catch(e){return{}}}
function gtAdd(k){var o=gt(),d=tkey();o[d]=o[d]||{};o[d][k]=(o[d][k]||0)+1;var ks=Object.keys(o).sort();while(ks.length>40)delete o[ks.shift()];try{localStorage.setItem('tau_gtime',JSON.stringify(o))}catch(e){}}
function gsum(o){var t=0;for(var k in o)t+=o[k];return t}
function gtToday(){return gsum(gt()[tkey()]||{})}
function gtWeek(){var o=gt(),t=0;for(var i=0;i<7;i++){var d=new Date();d.setDate(d.getDate()-i);t+=gsum(o[tkey(d)]||{})}return t}
function gtGame(k){var o=gt(),t=0;for(var d in o)t+=o[d][k]||0;return t}
function fmtT(sec){var m=Math.floor(sec/60);if(sec<60)return sec+' giây';if(m<60)return m+' phút';return Math.floor(m/60)+' giờ '+(m%60)+' phút'}
function gtm(k){var t=gtGame(k);return t>=60?' · đã chơi '+fmtT(t):''}
function glim(){try{return+localStorage.getItem('tau_glimit')||0}catch(e){return 0}}
function gstat(){var l=glim();return '<div class="ghero" style="margin-top:8px;background:var(--tau-surface-soft)!important;color:var(--tau-ink)!important;box-shadow:none"><b style="color:var(--tau-ink)!important">⏱ Hôm nay: '+fmtT(gtToday())+'</b><span style="color:var(--tau-muted)!important;opacity:1!important">7 ngày qua: '+fmtT(gtWeek())+' · Giới hạn mỗi ngày: <button id="glim" class="b w" style="padding:3px 10px;font-size:12px;display:inline-block">'+(l?l+' phút':'Tắt')+' ⟳</button></span></div>'}
function limitCheck(){var l=glim();if(!l||!curG)return;if(gtToday()>=l*60+glimExtra&&!glimBox){glimBox=document.createElement('div');glimBox.style.cssText='position:fixed;left:12px;right:12px;top:12px;z-index:99;background:#7C2D12;color:#fff;border-radius:16px;padding:14px;box-shadow:0 8px 30px rgba(0,0,0,.35)';
 glimBox.innerHTML='<b>⏰ Hôm nay bạn đã chơi '+fmtT(gtToday())+'</b><div style="font-size:13px;margin:4px 0 10px;opacity:.9">Đã chạm mức giới hạn '+l+' phút. Nghỉ mắt, đứng dậy đi lại một chút nhé.</div><div style="display:flex;gap:8px"><button id="gl1" style="flex:1;padding:10px;border:0;border-radius:10px;background:#fff;color:#7C2D12;font-weight:700">Về menu</button><button id="gl2" style="flex:1;padding:10px;border:0;border-radius:10px;background:rgba(255,255,255,.2);color:#fff">Chơi thêm 10 phút</button></div>';
 document.body.appendChild(glimBox);glimBox.querySelector('#gl1').onclick=function(){glimBox.remove();glimBox=null;glimExtra+=0;menu()};glimBox.querySelector('#gl2').onclick=function(){glimExtra+=600;glimBox.remove();glimBox=null}}}
setInterval(function(){if(curG&&!document.hidden){gtAdd(curG);limitCheck()}},1000);
Object.keys(G).forEach(function(k){if(k=='stress'||typeof G[k]!='function')return;var f=G[k];G[k]=function(){curG=k;return f.apply(this,arguments)}});
if(typeof ST!='undefined')Object.keys(ST).forEach(function(k){if(typeof ST[k]!='function')return;var f=ST[k];ST[k]=function(){curG='st:'+k;return f.apply(this,arguments)}});

menu();
})();
