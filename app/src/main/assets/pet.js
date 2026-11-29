// Nuôi cún trong khu vườn: cảnh giả 3D (phối cảnh, đổ bóng, đổ sáng), vẽ hoàn toàn bằng canvas, không cần mạng.
ST.pet=function(){dogGame()};
ST.img=ST.pet;
function dogGame(){
stFrame('Bơ trong khu vườn','<canvas id="c" width="400" height="560" style="touch-action:none"></canvas><div class="tray" id="tr"></div><div style="display:flex;gap:8px;margin-top:6px"><button class="b w" id="ballb" style="flex:1">🎾 Ném bóng</button><button class="b w" id="callb" style="flex:1">👋 Gọi Bơ lại</button></div><div class="msg" style="font-size:13px;font-weight:normal;margin-top:6px">Chạm đất: Bơ chạy tới · Chạm Bơ: xoa · Kéo đồ ăn thả xuống vườn</div>');
var c=document.getElementById('c'),x=c.getContext('2d'),W=400,H=560,HZ=190;
var FOODS=[['🦴','Xương',22,5,'Gâu! Ngon quá!'],['🍖','Thịt',26,6,'Hùm hùm~'],['🍗','Đùi gà',20,6,'Thơm ghê!'],['🧀','Phô mai',10,8,'Thích nhất luôn!'],['🥛','Sữa',12,4,'Lém lém~'],['🥕','Cà rốt',8,3,'Giòn quá!']];
var D;try{D=JSON.parse(localStorage.getItem('tau_dog')||'null')}catch(e){}if(!D)D={s:60,j:60,t:Date.now()};
var hrs=Math.max(0,(Date.now()-D.t)/3600000);D.s=Math.max(15,D.s-hrs*8);D.j=Math.max(20,D.j-hrs*5);
function sv(){D.t=Date.now();try{localStorage.setItem('tau_dog',JSON.stringify(D))}catch(e){}}
function sc(y){return .36+(y-HZ)/(H-HZ)*.86}
var dog={x:200,y:400,dir:1,tx:null,ty:null,ph:0,mode:'idle',until:0,hold:null,spd:0,head:0},foods=[],ball=null,P=[],bubble=null,drag=null,stroking=false,sd=0,lp=null,lastAct=Date.now(),sleeping=false,pk=null,happyUntil=0,nextBlink=Date.now()+2000,blinkUntil=0,nextChat=Date.now()+20000,nextHun=0,nextDec=Date.now()+60000,nextSave=Date.now()+10000,wanderAt=Date.now()+6000,pokes=[];
function say(t,ms){bubble={t:t,until:Date.now()+(ms||2800)}}
function heart(px,py){P.push({k:'h',x:px,y:py,vx:(Math.random()-.5)*1.2,vy:-1.3-Math.random(),l:1})}
function crumb(px,py){for(var i=0;i<6;i++)P.push({k:'c',x:px,y:py,vx:(Math.random()-.5)*3,vy:-1-Math.random()*2,l:1})}
function wake(){if(sleeping){sleeping=false;say('Gâu? Mình dậy rồi!',1800)}lastAct=Date.now()}
function happy(ms){happyUntil=Date.now()+ms}
function goTo(px,py){dog.tx=Math.max(92,Math.min(W-92,px));dog.ty=Math.max(250,Math.min(525,py));dog.mode='walk'}
function stand(){dog.tx=null;dog.ty=null;if(dog.mode=='walk')dog.mode='idle'}
var tr=document.getElementById('tr');
FOODS.forEach(function(f,i){var b=document.createElement('button');b.textContent=f[0];b.title=f[1];b.style.width='50px';
b.addEventListener('pointerdown',function(e){e.preventDefault();wake();var p=pos(e);drag={i:i,x:p[0],y:p[1],moved:0}});tr.appendChild(b)});
function pos(e){var r=c.getBoundingClientRect();return[(e.clientX-r.left)/r.width*W,(e.clientY-r.top)/r.height*H]}
function dogHit(p){var s=sc(dog.y)*.62;return Math.abs(p[0]-dog.x)<95*s&&p[1]>dog.y-175*s&&p[1]<dog.y+10}
document.getElementById('ballb').onclick=function(){wake();if(ball)return;var bx=60+Math.random()*280,by=300+Math.random()*190;ball={x:bx,y:by,z:200,vz:0,bn:0,st:'fly',held:false};beep(500,.08);say('Gâu gâu! Đi nhặt bóng!',1800)};
document.getElementById('callb').onclick=function(){wake();goTo(200,430);say('Bơ tới đây!',1400)};
c.addEventListener('pointerdown',function(e){var p=pos(e);try{c.setPointerCapture(e.pointerId)}catch(z){}wake();lp=p;pk=p;
if(dogHit(p)){stroking=true;sd=0;stand();dog.mode='pet';happy(900);var n=Date.now();pokes=pokes.filter(function(t){return n-t<4000});pokes.push(n);beep(650+Math.random()*250,.06);buzz(8)}
else if(p[1]>HZ+40){goTo(p[0],p[1]);if(Math.random()<.4)say('Gâu!',900);beep(400,.04)}});
c.addEventListener('pointermove',function(e){var p=pos(e);pk=p;if(stroking&&lp){if(!dogHit(p))return;var d=Math.hypot(p[0]-lp[0],p[1]-lp[1]);sd+=d;lastAct=Date.now();happy(500);
if(sd>70){sd=0;heart(p[0]+(Math.random()-.5)*40,p[1]-30);D.j=Math.min(100,D.j+1.5);beep(180+Math.random()*40,.12);buzz(6);if(D.j>90&&Math.random()<.15)say('Sướng quá, cảm ơn bạn!',2200)}}lp=p});
function upC(){if(stroking){stroking=false;if(dog.mode=='pet')dog.mode='idle';sv()}lp=null}
c.addEventListener('pointerup',upC);c.addEventListener('pointercancel',upC);
function wmove(e){if(!drag)return;var p=pos(e);drag.moved+=Math.hypot(p[0]-drag.x,p[1]-drag.y);drag.x=p[0];drag.y=p[1];pk=p}
function wup(e){if(!drag)return;var d=drag;drag=null;var r=c.getBoundingClientRect(),inside=e.clientX>=r.left&&e.clientX<=r.right&&e.clientY>=r.top&&e.clientY<=r.bottom;
var tap=d.moved<12,fx=tap?dog.x+70*sc(dog.y)*dog.dir*.62:d.x,fy=tap?dog.y+6:d.y;
if(!tap&&!inside)return;
if(fy<HZ+60)fy=HZ+60;
if(D.s>=96){say('No rồi, cảm ơn nha!',2200);beep(250,.1);return}
if(foods.length>=3)foods.shift();foods.push({i:d.i,x:fx,y:Math.min(fy,535),z:tap?0:40,vz:0});
}
window.addEventListener('pointermove',wmove);window.addEventListener('pointerup',wup);
function eatFood(f){var F=FOODS[f.i];D.s=Math.min(100,D.s+F[2]);D.j=Math.min(100,D.j+F[3]);say(F[4],2400);happy(1800);crumb(f.x,f.y-20);for(var k=0;k<3;k++)heart(dog.x+(Math.random()-.5)*80,dog.y-150*sc(dog.y));sv()}
function rr(a,b,w,h,r){x.beginPath();x.moveTo(a+r,b);x.arcTo(a+w,b,a+w,b+h,r);x.arcTo(a+w,b+h,a,b+h,r);x.arcTo(a,b+h,a,b,r);x.arcTo(a,b,a+w,b,r);x.closePath()}
function ell(a,b,rx,ry,r){x.beginPath();x.ellipse(a,b,rx,ry,r||0,0,7)}
function sph(a,b,rx,ry,c0,c1,rot){var g=x.createRadialGradient(a-rx*.35,b-ry*.45,Math.min(rx,ry)*.1,a,b,Math.max(rx,ry)*1.05);g.addColorStop(0,c0);g.addColorStop(1,c1);x.fillStyle=g;ell(a,b,rx,ry,rot);x.fill()}
function bar(px,py,v,ic){x.font='18px sans-serif';x.textAlign='left';x.textBaseline='middle';x.fillStyle='#1F2937';x.fillText(ic,px,py);x.fillStyle='rgba(255,255,255,.7)';rr(px+26,py-5,90,10,5);x.fill();x.fillStyle=v<30?'#EF4444':'#F59E0B';rr(px+26,py-5,Math.max(4,90*v/100),10,5);x.fill()}
/* ---------- Cảnh ---------- */
var TREES=[[60,215,1],[340,222,1.1],[180,205,.8],[300,205,.75]],BUSH=[[120,300,1],[330,380,1.1],[40,450,1.3]],FL=[],i0;
for(i0=0;i0<34;i0++)FL.push([20+Math.random()*360,215+Math.random()*320,['#F472B6','#FDE047','#FFFFFF','#FB923C','#A78BFA'][i0%5]]);
function bgScene(now){
var g=x.createLinearGradient(0,0,0,HZ);g.addColorStop(0,'#8EC9F2');g.addColorStop(1,'#E3F4FF');x.fillStyle=g;x.fillRect(0,0,W,HZ);
x.fillStyle='rgba(255,255,255,.85)';[[70,50,36],[110,44,28],[290,70,32],[330,64,24]].forEach(function(q,i){var o=(now/9000+i*.3)%1.4*60-30;ell(q[0]+o,q[1],q[2],q[2]*.5);x.fill();ell(q[0]+o+q[2]*.6,q[1]+4,q[2]*.62,q[2]*.4);x.fill()});
x.fillStyle='#9CCB8A';x.beginPath();x.moveTo(0,HZ);x.quadraticCurveTo(100,HZ-60,210,HZ-12);x.quadraticCurveTo(310,HZ-52,W,HZ-6);x.lineTo(W,HZ);x.fill();
var gg=x.createLinearGradient(0,HZ,0,H);gg.addColorStop(0,'#A9D98B');gg.addColorStop(1,'#5FA64E');x.fillStyle=gg;x.fillRect(0,HZ,W,H-HZ);
// sọc cỏ theo phối cảnh
for(var k=0;k<9;k++){var y0=HZ+Math.pow(k/9,1.6)*(H-HZ),y1=HZ+Math.pow((k+.5)/9,1.6)*(H-HZ);x.fillStyle='rgba(255,255,255,.05)';x.fillRect(0,y0,W,y1-y0)}
// hàng rào
x.fillStyle='#F3E3C7';x.strokeStyle='#CBB58E';x.lineWidth=1;for(var k=0;k<26;k++){var fx=k*16-4;rr(fx,HZ-16,9,26,3);x.fill();x.stroke()}x.fillStyle='#E8D2AA';x.fillRect(0,HZ-9,W,4);x.fillRect(0,HZ+1,W,4);
// ao nhỏ
var pg=x.createRadialGradient(95,360,5,95,360,70);pg.addColorStop(0,'#8FD3F4');pg.addColorStop(1,'#4FA3D6');x.fillStyle='#C9B38A';ell(95,362,76,28);x.fill();x.fillStyle=pg;ell(95,360,68,22);x.fill();x.strokeStyle='rgba(255,255,255,.6)';x.lineWidth=2;for(var k=0;k<3;k++){x.beginPath();x.ellipse(80+k*20,356+k*3,10,3,0,0,Math.PI*2);x.globalAlpha=.5+.5*Math.sin(now/500+k);x.stroke()}x.globalAlpha=1}
function shadow(px,py,s,w){x.fillStyle='rgba(30,60,25,.28)';ell(px,py+2,w*s,w*s*.28);x.fill()}
function drawTree(t){var s=sc(t[1])*t[2];x.save();x.translate(t[0],t[1]);shadow(0,0,s,46);x.fillStyle='#8B5A2B';rr(-7*s,-70*s,14*s,70*s,4*s);x.fill();sph(0,-105*s,44*s,40*s,'#7BD36B','#2F8F3F');sph(-24*s,-86*s,28*s,26*s,'#6BC95E','#2A803A');sph(26*s,-88*s,28*s,26*s,'#78D068','#2A803A');x.restore()}
function drawBush(t){var s=sc(t[1])*t[2]*.7;x.save();x.translate(t[0],t[1]);shadow(0,0,s,40);sph(-14*s,-18*s,26*s,20*s,'#74CE63','#2F8F3F');sph(14*s,-16*s,26*s,20*s,'#6BC95E','#2A803A');sph(0,-30*s,24*s,20*s,'#7BD36B','#2F8F3F');x.restore()}
function drawHouse(){var s=sc(250);x.save();x.translate(310,260);shadow(0,0,s,60);x.fillStyle='#C2742F';rr(-42*s,-62*s,84*s,62*s,3);x.fill();x.fillStyle='#8A4A1C';x.beginPath();x.moveTo(-52*s,-60*s);x.lineTo(0,-104*s);x.lineTo(52*s,-60*s);x.closePath();x.fill();x.fillStyle='#3B2414';x.beginPath();x.arc(0,-24*s,17*s,Math.PI,0);x.lineTo(17*s,0);x.lineTo(-17*s,0);x.fill();x.fillStyle='#FFF1DC';x.font='bold '+Math.round(10*s)+'px sans-serif';x.textAlign='center';x.fillText('BƠ',0,-48*s);x.restore()}
function flowerDraw(f){var s=sc(f[1]);x.strokeStyle='#3E8E41';x.lineWidth=1.5*s;x.beginPath();x.moveTo(f[0],f[1]);x.lineTo(f[0],f[1]-9*s);x.stroke();x.fillStyle=f[2];ell(f[0],f[1]-10*s,3.5*s,3.5*s);x.fill();x.fillStyle='#FACC15';ell(f[0],f[1]-10*s,1.4*s,1.4*s);x.fill()}
/* ---------- Chú chó (cùng một bộ phận, đổ sáng cầu để có khối) ---------- */
function drawDog(now){var s=sc(dog.y)*.62,walking=dog.mode=='walk'||dog.mode=='carry'&&dog.spd>.1,e=sleeping?'sleep':(now<happyUntil||stroking)?'happy':'idle',bl=now<blinkUntil;
var sit=!walking&&!sleeping&&dog.mode=='idle'&&now-lastAct>4000,eat=dog.mode=='eat',lie=sleeping;
var spd=dog.spd,wag=Math.sin(now/(e=='happy'||ball?70:sleeping?1500:420))*(e=='happy'||ball?.5:sleeping?.04:.2);
x.save();x.translate(dog.x,dog.y);shadow(0,0,s,82);x.scale(dog.dir*s,s);x.translate(-35,0);
var bob=walking?Math.abs(Math.sin(dog.ph))*-4:Math.sin(now/620)*1.2,by=lie?14:sit?4:0;
var LEG='#C98B3E',LEGD='#A8702E',PAW='#FFF1DC';
function leg(lx,off,col,front){var sw=walking?Math.sin(dog.ph+off)*22:0,lift=walking?Math.max(0,Math.cos(dog.ph+off))*10:0,top=-52+by+bob;
 if(lie){x.strokeStyle=col;x.lineWidth=18;x.lineCap='round';x.beginPath();x.moveTo(lx,-30+by);x.lineTo(lx+(front?30:-16),-8);x.stroke();sph(lx+(front?36:-20),-8,15,8,PAW,'#E6CBA1');return}
 if(sit&&!front){x.strokeStyle=col;x.lineWidth=20;x.lineCap='round';x.beginPath();x.moveTo(lx,-46);x.lineTo(lx+22,-10);x.stroke();sph(lx+28,-8,16,8,PAW,'#E6CBA1');return}
 x.strokeStyle=col;x.lineWidth=19;x.lineCap='round';x.beginPath();x.moveTo(lx,top);x.lineTo(lx+sw*.5,top+30);x.lineTo(lx+sw,-8-lift);x.stroke();sph(lx+sw+5,-7-lift,15,8,PAW,'#E6CBA1')}
// đuôi
x.save();x.translate(-62,-82+by+bob);x.rotate(-.7+wag+(sit?.2:0));x.strokeStyle='#D9984A';x.lineWidth=15;x.lineCap='round';x.beginPath();x.moveTo(0,0);x.quadraticCurveTo(-16,-22,-8,-44);x.stroke();x.strokeStyle='#F5C98B';x.lineWidth=9;x.beginPath();x.moveTo(-1,-2);x.quadraticCurveTo(-14,-22,-7,-42);x.stroke();x.restore();
leg(-42,Math.PI,LEGD,false);leg(46,0,LEGD,true);
// thân
var ty=sit?-.28:0;x.save();x.translate(-62,-30);x.rotate(ty);x.translate(62,30);
sph(0,-70+by+bob,74,44,'#F6C98A','#C98B3E');sph(6,-52+by+bob,52,28,'#FFF3DF','#EBD3AE');x.restore();
leg(-26,0,LEG,false);leg(62,Math.PI,LEG,true);
// đầu
var hy=eat?24:0,hx=0;x.save();x.translate(hx,hy);
sph(86,-126+by+bob,42,40,'#F9D49B','#C98B3E');
// tai
x.save();x.translate(70,-150+by+bob);x.rotate(.5+(walking?Math.sin(dog.ph*2)*.15:0)+(e=='happy'?.15:0));sph(0,20,20,38,'#B9772F','#7E4A17');x.restore();
sph(120,-112+by+bob,26,19,'#FFF3DF','#E9CFA6');
x.fillStyle='#2B2230';ell(142,-118+by+bob,7,5.5);x.fill();x.fillStyle='rgba(255,255,255,.7)';ell(140,-120+by+bob,2.4,1.6);x.fill();
// mắt
if(e=='sleep'||bl){x.strokeStyle='#2B2230';x.lineWidth=3.5;x.lineCap='round';x.beginPath();x.arc(100,-136+by+bob,8,Math.PI*.1,Math.PI*.9);x.stroke()}
else if(e=='happy'){x.strokeStyle='#2B2230';x.lineWidth=3.5;x.lineCap='round';x.beginPath();x.arc(100,-130+by+bob,8,Math.PI*1.1,Math.PI*1.9);x.stroke()}
else{x.fillStyle='#2B2230';ell(100,-136+by+bob,6.5,8);x.fill();x.fillStyle='#fff';ell(98,-139+by+bob,2.4,2.8);x.fill()}
// miệng
x.strokeStyle='#2B2230';x.lineWidth=2.5;x.lineCap='round';
if(eat){var o=Math.abs(Math.sin(now/110));x.fillStyle='#7A2E3C';ell(124,-96+by+bob+o*3,12,3+o*8);x.fill()}
else if(e=='happy'){x.fillStyle='#7A2E3C';x.beginPath();x.arc(122,-103+by+bob,12,.05*Math.PI,.95*Math.PI);x.closePath();x.fill();x.fillStyle='#F28B9B';ell(122,-93+by+bob+Math.sin(now/120)*2,6,5);x.fill()}
else{x.beginPath();x.moveTo(114,-100+by+bob);x.quadraticCurveTo(124,-94+by+bob,134,-102+by+bob);x.stroke()}
// má hồng
x.fillStyle=e=='happy'?'rgba(255,120,120,.55)':'rgba(255,140,140,.3)';ell(104,-110+by+bob,9,5.5);x.fill();
if(dog.mode=='carry'){ball&&ball.held&&(x.fillStyle='#C6E23A',ell(136,-94+by+bob,10,10),x.fill())}
x.restore();x.restore()}
function foodDraw(f){var s=sc(f.y);shadow(f.x,f.y,s,16);x.font=Math.round(34*s+6)+'px serif';x.textAlign='center';x.textBaseline='middle';x.fillText(FOODS[f.i][0],f.x,f.y-14*s-f.z)}
function ballDraw(){var s=sc(ball.y);shadow(ball.x,ball.y,s,12);x.fillStyle='#C6E23A';x.strokeStyle='#8FA51F';x.lineWidth=2;ell(ball.x,ball.y-9*s-ball.z,10*s+2,10*s+2);x.fill();x.stroke();x.strokeStyle='#fff';x.lineWidth=1.5;x.beginPath();x.arc(ball.x-9*s,ball.y-9*s-ball.z,8*s,-.9,.9);x.stroke()}
function parts(){P.forEach(function(p){p.x+=p.vx;p.y+=p.vy;if(p.k=='h'){p.vy*=.99;p.l-=.012;x.globalAlpha=Math.max(0,p.l);x.font='26px sans-serif';x.textAlign='center';x.fillText('💗',p.x,p.y)}
else if(p.k=='c'){p.vy+=.18;p.l-=.03;x.globalAlpha=Math.max(0,p.l);x.fillStyle='#D9A15E';ell(p.x,p.y,3,3);x.fill()}
else if(p.k=='z'){p.l-=.01;p.x+=Math.sin(p.l*8)*.3;x.globalAlpha=Math.max(0,p.l);x.fillStyle='#fff';x.font='bold '+(16+(1-p.l)*14)+'px sans-serif';x.textAlign='center';x.fillText('Z',p.x,p.y)}
x.globalAlpha=1});P=P.filter(function(p){return p.l>0})}
function bubbleDraw(){if(!bubble)return;var n=Date.now();if(n>bubble.until){bubble=null;return}var a=Math.min(1,(bubble.until-n)/300);x.globalAlpha=a;x.font='bold 16px sans-serif';x.textAlign='center';var w=x.measureText(bubble.t).width+26;x.fillStyle='#fff';x.strokeStyle='#E5D5C5';x.lineWidth=2;rr(200-w/2,46,w,34,17);x.fill();x.stroke();x.fillStyle='#1F2937';x.textBaseline='middle';x.fillText(bubble.t,200,63);x.globalAlpha=1}
var lt=Date.now();
loop(function(){var now=Date.now(),dt=Math.min(50,now-lt)/16.7;lt=now;
if(!sleeping&&now-lastAct>60000&&dog.mode=='idle'&&!foods.length&&!ball){sleeping=true;say('Zzz…',1500)}
if(sleeping&&Math.random()<.012)P.push({k:'z',x:dog.x+40,y:dog.y-90*sc(dog.y),vx:.3,vy:-.5,l:1});
if(!sleeping&&now>nextBlink){blinkUntil=now+130;nextBlink=now+2200+Math.random()*3500}
// bóng bay
if(ball&&!ball.held){ball.vz-=.7*dt;ball.z+=ball.vz*dt;if(ball.z<=0){ball.z=0;ball.vz=ball.bn<3?-ball.vz*.55+ (ball.bn==0?9:0):0;ball.bn++;if(ball.bn<4)beep(300,.04)}ball.st=ball.bn>=3?'rest':'fly'}
foods.forEach(function(f){if(f.z>0){f.vz-=.7*dt;f.z+=f.vz*dt;if(f.z<=0){f.z=0;f.vz=0}}});
// bộ não của Bơ
if(dog.mode!='pet'&&dog.mode!='eat'&&!sleeping){
 if(dog.mode=='carry'){var home=[200,430];goTo(home[0],home[1]);dog.mode='carry'}
 else if(!ball||ball.held){var f=foods[0];if(f&&dog.mode!='walk'||f&&dog.mode=='walk'&&(dog.tx!=f.x||dog.ty!=f.y)){goTo(f.x-50*sc(f.y)*dog.dir*0,f.y)}}
 if(!ball&&foods.length===0&&dog.mode=='idle'&&now>wanderAt){wanderAt=now+7000+Math.random()*7000;goTo(60+Math.random()*280,300+Math.random()*220)}
 if(ball&&!ball.held&&ball.z<5&&ball.bn>=2){if(dog.mode!='walk'||dog.tx!=ball.x){goTo(ball.x,ball.y)}}
}
// di chuyển
if(dog.tx!=null){var dx=dog.tx-dog.x,dy=dog.ty-dog.y,d=Math.hypot(dx,dy),sp=(ball&&!ball.held?4.2:foods.length?3.2:2.4)*dt*(.6+sc(dog.y)*.5);
 if(d<=Math.max(sp,3)){dog.x=dog.tx;dog.y=dog.ty;dog.tx=null;dog.ty=null;dog.spd=0;if(dog.mode=='walk')dog.mode='idle';arrive()}
 else{dog.x+=dx/d*sp;dog.y+=dy/d*sp;if(Math.abs(dx)>3)dog.dir=dx>0?1:-1;dog.ph+=sp*.2;dog.spd=sp;if(dog.mode=='idle')dog.mode='walk'}}
else dog.spd=0;
if(dog.mode=='eat'&&now>dog.until){dog.mode='idle';eatFood(dog.hold);dog.hold=null}
if(dog.mode=='carry'&&dog.tx==null)arrive();
bg_();
var items=[];TREES.forEach(function(t){items.push([t[1],drawTree,t])});BUSH.forEach(function(t){items.push([t[1],drawBush,t])});items.push([250,drawHouse,null]);FL.forEach(function(f){items.push([f[1],flowerDraw,f])});foods.forEach(function(f){items.push([f.y,foodDraw,f])});if(ball&&!ball.held)items.push([ball.y,ballDraw,null]);items.push([dog.y,function(){drawDog(now)},null]);
items.sort(function(a,b){return a[0]-b[0]}).forEach(function(it){it[1](it[2])});
// bóng ngậm
bar(14,22,D.s,'🍖');bar(150,22,D.j,'💗');
if(drag){x.font='48px serif';x.textAlign='center';x.textBaseline='middle';x.fillText(FOODS[drag.i][0],drag.x,drag.y-6)}
if(stroking&&lp){x.save();x.translate(lp[0],lp[1]-24);x.rotate(Math.sin(Date.now()/110)*.2);x.font='54px sans-serif';x.textAlign='center';x.textBaseline='middle';x.fillText('✋',0,0);x.restore()}
parts();bubbleDraw();
if(!sleeping&&dog.mode=='idle'&&!drag&&!stroking){if(now>nextChat){nextChat=now+30000+Math.random()*25000;say(['Hôm nay bạn học được gì rồi?','Nhớ uống nước nhé 💧','Nghỉ mắt một chút nha','Gâu gâu! Chơi với mình đi','Mình thích khu vườn này lắm'][Math.floor(Math.random()*5)],2800)}
 if(D.s<35&&now>nextHun){nextHun=now+30000;say('Bụng réo rồi…',2600);beep(120,.25)}}
if(now>nextDec){nextDec=now+60000;D.s=Math.max(15,D.s-.8);D.j=Math.max(20,D.j-.5)}
if(now>nextSave){nextSave=now+10000;sv()}});
function bg_(){bgScene(Date.now())}
function arrive(){var now=Date.now();
 if(ball&&ball.held){ball=null;dog.mode='idle';happy(2200);say('Gâu! Bơ mang bóng về rồi!',2400);D.j=Math.min(100,D.j+6);D.s=Math.max(15,D.s-2);for(var k=0;k<3;k++)heart(dog.x+(Math.random()-.5)*80,dog.y-150*sc(dog.y));sv();return}
 if(ball&&!ball.held&&Math.hypot(ball.x-dog.x,ball.y-dog.y)<30){ball.held=true;dog.mode='carry';beep(600,.05);return}
 if(foods.length){var f=foods[0],d=Math.hypot(f.x-dog.x,f.y-dog.y);if(d<40){foods.shift();if(D.s>=96){say('No rồi, cảm ơn nha!',2200);return}dog.mode='eat';dog.until=now+1500;dog.hold=f;dog.dir=f.x>=dog.x?1:-1;beep(260,.04);buzz(5);return}}
 lastAct=Math.max(lastAct,now-1000)}
var _s=stop;stop=function(){_s&&_s();sv();window.removeEventListener('pointermove',wmove);window.removeEventListener('pointerup',wup)};
say('Gâu! Chào bạn, mình là Bơ 🐶',3000)}
