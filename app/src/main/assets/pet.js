ST.pet=function(){petGame()};
// Backward-compatible entry for the original 'Bạn nhỏ của bạn' menu item.
ST.img=ST.pet;
function petGame(){
stFrame('Bạn nhỏ của bạn','<canvas id="c" width="400" height="520" style="touch-action:none"></canvas><div class="tray" id="tr"></div><div class="msg" style="font-size:13px;font-weight:normal;color:#6B7280">Vuốt lên đầu để xoa · chạm bụng để cù · kéo đồ ăn vào miệng (hoặc chạm một lần)</div>');
var c=document.getElementById('c'),x=c.getContext('2d');
var FOODS=[['🍙','Cơm nắm',22,4,'Ngon quá!'],['🍎','Táo',14,4,'Giòn quá~'],['🍓','Dâu',10,7,'Ngọt ghê!'],['🍪','Bánh quy',16,8,'Mmm, thích nhất!'],['🥛','Sữa',12,4,'Ực ực… ấm bụng']];
var D;try{D=JSON.parse(localStorage.getItem('tau_pet')||'null')}catch(e){}if(!D)D={s:60,j:60,t:Date.now()};
var hrs=Math.max(0,(Date.now()-D.t)/3600000);D.s=Math.max(15,D.s-hrs*8);D.j=Math.max(20,D.j-hrs*5);
function sv(){D.t=Date.now();try{localStorage.setItem('tau_pet',JSON.stringify(D))}catch(e){}}
function Sp(t,k,d){return{p:t,v:0,t:t,k:k||.16,d:d||.74}}function st(s){s.v+=(s.t-s.p)*s.k;s.v*=s.d;s.p+=s.v}
var sy=Sp(1),sx=Sp(1),rot=Sp(0),hop=Sp(0),ear=Sp(0,.2,.7);
var ex='idle',exUntil=0,sleeping=false,lastAct=Date.now(),nextBlink=Date.now()+2000,blinkUntil=0,bubble=null,P=[],pk=null,stroking=false,sd=0,lp=null,look=[0,0],pokes=[],feeds=[],drag=null,eating=null,nextChat=Date.now()+25000,nextHun=Date.now()+30000,nextDec=Date.now()+60000,nextSave=Date.now()+10000;
function say(t,ms){bubble={t:t,until:Date.now()+(ms||2800)}}
function set(e,ms){ex=e;exUntil=Date.now()+ms}
function heart(px,py){P.push({k:'h',x:px,y:py,vx:(Math.random()-.5)*1.2,vy:-1.3-Math.random(),l:1})}
function crumb(px,py){for(var i=0;i<6;i++)P.push({k:'c',x:px,y:py,vx:(Math.random()-.5)*3,vy:-1-Math.random()*2,l:1})}
function wake(){if(sleeping){sleeping=false;set('surprise',700);say('Ơ… mình dậy rồi!',1800);sy.v+=.06}lastAct=Date.now()}
var tr=document.getElementById('tr');
FOODS.forEach(function(f,i){var b=document.createElement('button');b.textContent=f[0];b.title=f[1];
b.addEventListener('pointerdown',function(e){e.preventDefault();wake();var p=pos(e);drag={i:i,x:p[0],y:p[1],x0:p[0],y0:p[1],moved:0}});tr.appendChild(b)});
function pos(e){var r=c.getBoundingClientRect();return[(e.clientX-r.left)/r.width*400,(e.clientY-r.top)/r.height*520]}
function inHead(p){return Math.abs(p[0]-200)<130&&p[1]>150&&p[1]<305}
function inBelly(p){return Math.abs(p[0]-200)<140&&p[1]>=305&&p[1]<435}
var MY=332;
function mouthD(p){return Math.hypot(p[0]-200,p[1]-MY)}
c.addEventListener('pointerdown',function(e){var p=pos(e);try{c.setPointerCapture(e.pointerId)}catch(x){}wake();lp=p;
if(inHead(p)){stroking=true;sd=0;set('happy',900)}
else if(inBelly(p)){hk='poke';var n=Date.now();pokes=pokes.filter(function(t){return n-t<4000});pokes.push(n);sy.v-=.09;sx.v+=.05;set('happy',900);beep(650+Math.random()*250,.07);buzz(10);heart(200+(Math.random()-.5)*80,300);if(pokes.length>7){say('Hihi, nhột quá!',1800)}}
else{pk=p}});
c.addEventListener('pointermove',function(e){var p=pos(e);pk=p;if(stroking&&lp){if(!inHead(p)){return}var d=Math.hypot(p[0]-lp[0],p[1]-lp[1]);sd+=d;lastAct=Date.now();rot.t=Math.max(-.12,Math.min(.12,(p[0]-200)/900));ear.t=1;sy.t=.95;sx.t=1.03;set('happy',700);
if(sd>70){sd=0;heart(p[0]+(Math.random()-.5)*40,p[1]-30);D.j=Math.min(100,D.j+1.5);beep(180+Math.random()*40,.12);buzz(6);if(D.j>90&&Math.random()<.15)say('Thích quá… cảm ơn bạn',2200)}}lp=p});
function upC(){if(stroking){stroking=false;rot.t=0;ear.t=0;sy.t=1;sx.t=1;sv()}lp=null}
c.addEventListener('pointerup',upC);c.addEventListener('pointercancel',upC);
function wmove(e){if(!drag)return;var p=pos(e);drag.moved+=Math.hypot(p[0]-drag.x,p[1]-drag.y);drag.x=p[0];drag.y=p[1];pk=p}
function wup(e){if(!drag)return;var d=drag;drag=null;var tap=d.moved<12;if(tap||mouthD([d.x,d.y])<85)feed(d.i,tap?null:[d.x,d.y]);else{P.push({k:'f',e:FOODS[d.i][0],x:d.x,y:d.y,vx:0,vy:0,l:1})}}
window.addEventListener('pointermove',wmove);window.addEventListener('pointerup',wup);
function feed(i,from){var n=Date.now();feeds=feeds.filter(function(t){return n-t<150000});
if(D.s>=96||feeds.length>=6){set('no',1600);rot.v+=.08;say('Mình no rồi, cảm ơn nha 😊',2600);beep(250,.1);return}
feeds.push(n);eating={i:i,start:n,end:n+1500,ch:0,x:from?from[0]:200,y:from?from[1]:430};set('eat',1500)}
var hk='poke';function finishEat(){hk='eat';var f=FOODS[eating.i];D.s=Math.min(100,D.s+f[2]);D.j=Math.min(100,D.j+f[3]);eating=null;set('happy',1800);say(f[4],2400);for(var k=0;k<3;k++)heart(200+(Math.random()-.5)*120,260);beep(740,.12);buzz(20);sv()}
function bar(px,py,v,ic){x.font='18px sans-serif';x.textAlign='left';x.textBaseline='middle';x.fillStyle='#1F2937';x.fillText(ic,px,py);x.fillStyle='#EFE6DE';rr(px+26,py-5,90,10,5);x.fill();x.fillStyle=v<30?'#EF4444':'#F26B1D';rr(px+26,py-5,Math.max(4,90*v/100),10,5);x.fill()}
function rr(a,b,w,h,r){x.beginPath();x.moveTo(a+r,b);x.arcTo(a+w,b,a+w,b+h,r);x.arcTo(a+w,b+h,a,b+h,r);x.arcTo(a,b+h,a,b,r);x.arcTo(a,b,a+w,b,r);x.closePath()}
function ell(a,b,rx,ry,r){x.beginPath();x.ellipse(a,b,rx,ry,r||0,0,7)}
function face(now,eatOpen){var E=sleeping?'sleep':ex,bl=now<blinkUntil;
var lx=look[0],ly=look[1];
[-48,48].forEach(function(ox){var X=ox,Y=-130;
 if(E=='happy'||E=='eat'&&eatOpen<.3||E=='full'){x.strokeStyle='#2B2230';x.lineWidth=5;x.lineCap='round';x.beginPath();x.arc(X,Y+6,15,Math.PI*1.12,Math.PI*1.88);x.stroke()}
 else if(E=='sleep'||E=='no'||bl){x.strokeStyle='#2B2230';x.lineWidth=5;x.lineCap='round';x.beginPath();if(E=='no'){x.moveTo(X-12,Y-6);x.lineTo(X+12,Y+4)}else x.arc(X,Y-6,14,Math.PI*.12,Math.PI*.88);x.stroke()}
 else{var big=E=='surprise'?1.25:1;x.fillStyle='#2B2230';ell(X+lx*.4,Y+ly*.4,14*big,18*big);x.fill();x.fillStyle='#fff';ell(X+lx*.4-5,Y+ly*.4-7,5,5.5);x.fill();ell(X+lx*.4+5,Y+ly*.4+6,2.2,2.2);x.fill()}});
x.fillStyle=(E=='happy'||E=='eat'||stroking)?'rgba(255,120,120,.6)':'rgba(255,140,140,.38)';ell(-82,-98,17,10);x.fill();ell(82,-98,17,10);x.fill();
x.strokeStyle='#2B2230';x.lineWidth=4;x.lineCap='round';
if(E=='eat'){var o=Math.abs(Math.sin(now/110))*.9;x.fillStyle='#8A3B4A';ell(0,-92,13,4+o*14);x.fill()}
else if(E=='surprise'||drag&&mouthD([drag.x,drag.y])<110){x.fillStyle='#8A3B4A';ell(0,-92,12,15);x.fill();if(drag){x.fillStyle='#F28B9B';ell(0,-86,8,6);x.fill()}}
else if(E=='sleep'){x.beginPath();x.arc(0,-98,5,0,Math.PI);x.stroke()}
else if(E=='no'){x.beginPath();x.moveTo(-9,-96);x.lineTo(9,-96);x.stroke()}
else if(E=='happy'){x.fillStyle='#8A3B4A';x.beginPath();x.arc(0,-102,14,.05*Math.PI,.95*Math.PI);x.closePath();x.fill()}
else{x.beginPath();x.arc(-6,-100,6,.1*Math.PI,.9*Math.PI);x.stroke();x.beginPath();x.arc(6,-100,6,.1*Math.PI,.9*Math.PI);x.stroke()}}
function drawChar(now){var br=Math.sin(now/(sleeping?900:620))*(sleeping?.022:.014),ew=Math.sin(now/300)*.04;
x.save();x.translate(200,432+hop.p);x.rotate(rot.p);x.scale(sx.p-br*.5,sy.p+br);
var body='#FFE6D0',line='#E4BE9C',pink='#FFB8B8';x.lineJoin='round';
[-1,1].forEach(function(s){x.save();x.translate(s*88,-188);x.rotate(s*(.35+ear.p*.3+ew*s));x.fillStyle=body;x.strokeStyle=line;x.lineWidth=4;x.beginPath();x.moveTo(-26,10);x.quadraticCurveTo(0,-70,28,8);x.closePath();x.fill();x.stroke();x.fillStyle=pink;x.beginPath();x.moveTo(-14,4);x.quadraticCurveTo(0,-38,15,3);x.closePath();x.fill();x.restore()});
[-1,1].forEach(function(s){x.fillStyle=body;x.strokeStyle=line;x.lineWidth=4;ell(s*56,-10,34,19);x.fill();x.stroke()});
var wave=(ex=='happy'||stroking)?Math.sin(now/110)*.25:0;
[-1,1].forEach(function(s){x.save();x.translate(s*122,-78);x.rotate(s*(.5+wave*s)+(eating?-s*.6:0));x.fillStyle=body;x.strokeStyle=line;x.lineWidth=4;ell(0,0,19,30);x.fill();x.stroke();x.restore()});
x.fillStyle=body;x.strokeStyle=line;x.lineWidth=5;ell(0,-112,128,108);x.fill();x.stroke();
x.fillStyle='#FFF6EC';ell(0,-70,66,48);x.fill();
x.save();x.translate(0,-218);x.rotate(Math.sin(now/700)*.08+rot.p*-1.5);x.strokeStyle='#5FA866';x.lineWidth=5;x.lineCap='round';x.beginPath();x.moveTo(0,4);x.quadraticCurveTo(4,-22,8,-38);x.stroke();x.fillStyle='#7BC47F';x.strokeStyle='#5FA866';x.lineWidth=3;
x.save();x.translate(8,-40);x.rotate(-.9);ell(-14,0,18,9);x.fill();x.stroke();x.restore();x.save();x.translate(8,-40);x.rotate(.5);ell(16,0,18,9);x.fill();x.stroke();x.restore();x.restore();
var eo=eating?Math.abs(Math.sin((now-eating.start)/110)):0;face(now,eo);x.restore()}

var GIRL_SPRITE = new Image();
GIRL_SPRITE.src = "data:image/webp;base64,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";
function drawGirl(now){
  if(!GIRL_SPRITE.complete || !GIRL_SPRITE.naturalWidth) return;
  var col=0,row=0;
  if(now<blinkUntil || sleeping){col=1;row=0}
  else if(ex==='surprise' || eating){col=2;row=0}
  else if(ex==='no'){col=2;row=2}
  else if(ex==='happy' || stroking){col=2;row=1}
  else if(ex==='confused'){col=0;row=1}
  else {col=0;row=0}
  var cell=GIRL_SPRITE.naturalWidth/3;
  var destW=330,destH=330;
  x.save();
  var bob=Math.sin(now/650)*2;
  x.translate(200,432+bob+hop.p);
  x.rotate(rot.p*.25);
  x.scale(sx.p,sy.p);
  x.shadowColor='rgba(40,45,80,.16)';
  x.shadowBlur=10;
  x.drawImage(GIRL_SPRITE,col*cell,row*cell,cell,cell,-destW/2,-destH,destW,destH);
  x.restore();
}
var night=false,IM={},tk0=0;try{var hr=new Date().getHours();night=hr>=21||hr<5;var nv=localStorage.getItem('tau_petnight');if(nv!==null)night=nv=='1'}catch(e){}
var KM={w:{idle:'w31',idle2:'w22',idle3:'w23',pat:['w02','w03','w32'],poke:'w10',poke2:'w11',surprise:'w01',eat:'w30',love:'w33',no:'w20',sleep:'w13',hungry:'w21'},d:{idle:'d00',idle2:'d22',idle3:'d20',pat:['d02','d03'],poke:'d12',poke2:'d22',surprise:'d01',eat:'d21',love:'d23',no:'d11',sleep:'d10',hungry:'d13'}};
function im(k){if(!IM[k]){var i=new Image();i.src=PETIMG[k];IM[k]=i}return IM[k]}
function tileKey(now){var m=KM[night?'d':'w'];
if(sleeping)return m.sleep;if(eating)return m.eat;if(stroking)return m.pat[Math.floor(now/900)%m.pat.length];
if(ex=='no')return m.no;if(ex=='surprise')return m.surprise;
if(ex=='happy')return hk=='eat'?m.love:(pokes.length>5?m.poke2:m.poke);
if(D.s<30)return m.hungry;
var ph=Math.floor(now/6000)%4;return ph==1?m.idle2:ph==3&&D.j>60?m.idle3:m.idle}
function drawImg(now){var k=tileKey(now),i=im(k);if(!i.complete||!i.naturalWidth)return;var br=Math.sin(now/(sleeping?900:620))*(sleeping?.018:.01),W=330,H=W*i.naturalHeight/i.naturalWidth;
x.save();x.translate(200,442+hop.p);x.rotate(rot.p*.35);x.scale(sx.p-br*.5,sy.p+br);x.shadowColor='rgba(120,90,60,.25)';x.shadowBlur=14;x.drawImage(i,-W/2,-H,W,H);x.restore()}
var nb=document.createElement('button');nb.className='b w';nb.style.cssText='width:100%;margin-top:6px';function nt(){nb.textContent=night?'☀️ Chuyển sang cảnh ban ngày':'🌙 Chuyển sang cảnh ban đêm'}nt();nb.onclick=function(){night=!night;try{localStorage.setItem('tau_petnight',night?'1':'0')}catch(e){}nt()};
function bg(){x.fillStyle='#FFF4EA';x.fillRect(0,0,400,520);var g=x.createRadialGradient(200,440,10,200,440,190);g.addColorStop(0,'#F6DFCB');g.addColorStop(1,'rgba(246,223,203,0)');x.fillStyle=g;ell(200,442,190,34);x.fill()}
function bubbleDraw(){if(!bubble)return;var n=Date.now();if(n>bubble.until){bubble=null;return}var a=Math.min(1,(bubble.until-n)/300);x.globalAlpha=a;x.font='bold 16px sans-serif';x.textAlign='center';x.textBaseline='middle';var w=x.measureText(bubble.t).width+28;x.fillStyle='#fff';x.strokeStyle='#E4BE9C';x.lineWidth=2;rr(200-w/2,58,w,40,16);x.fill();x.stroke();x.beginPath();x.moveTo(190,97);x.lineTo(200,112);x.lineTo(212,97);x.closePath();x.fill();x.fillStyle='#1F2937';x.fillText(bubble.t,200,79);x.globalAlpha=1}
function parts(){P.forEach(function(p){p.x+=p.vx;p.y+=p.vy;if(p.k=='h'){p.vy*=.99;p.l-=.012;x.globalAlpha=Math.max(0,p.l);x.fillStyle='#F472B6';x.font='26px sans-serif';x.textAlign='center';x.fillText('♥',p.x,p.y)}
else if(p.k=='c'){p.vy+=.18;p.l-=.03;x.globalAlpha=Math.max(0,p.l);x.fillStyle='#D9A15E';ell(p.x,p.y,3,3);x.fill()}
else if(p.k=='z'){p.l-=.01;p.x+=Math.sin(p.l*8)*.3;x.globalAlpha=Math.max(0,p.l);x.fillStyle='#6B7280';x.font='bold '+(16+(1-p.l)*14)+'px sans-serif';x.textAlign='center';x.fillText('Z',p.x,p.y)}
else if(p.k=='f'){p.vy+=.5;p.l-=.02;x.globalAlpha=Math.max(0,p.l);x.font='44px serif';x.textAlign='center';x.textBaseline='middle';x.fillText(p.e,p.x,Math.min(p.y,470));if(p.y>470)p.vy=0}
x.globalAlpha=1});P=P.filter(function(p){return p.l>0})}
loop(function(){var now=Date.now();
[sy,sx,rot,hop,ear].forEach(st);
if(!stroking){sy.t=1;sx.t=1}
if(now>exUntil&&!eating)ex='idle';
if(!sleeping&&now-lastAct>50000&&!eating){sleeping=true;say('Zzz…',1500)}
if(sleeping&&Math.random()<.012)P.push({k:'z',x:270,y:230,vx:.3,vy:-.5,l:1});
if(!sleeping&&now>nextBlink){blinkUntil=now+130;nextBlink=now+2200+Math.random()*3500}
var tgt=pk&&!sleeping?[Math.max(-7,Math.min(7,(pk[0]-200)/22)),Math.max(-5,Math.min(5,(pk[1]-250)/30))]:[0,0];look[0]+=(tgt[0]-look[0])*.12;look[1]+=(tgt[1]-look[1])*.12;
if(eating){var el=now-eating.start;if(Math.floor(el/300)>eating.ch){eating.ch++;sy.v-=.05;sx.v+=.03;beep(260+Math.random()*120,.04);crumb(200,MY+13);buzz(5)}if(now>=eating.end)finishEat()}
if(!sleeping&&!eating&&!stroking&&!drag){if(now>nextChat){nextChat=now+30000+Math.random()*25000;say(['Hôm nay bạn học được gì rồi?','Nhớ uống nước nhé 💧','Nghỉ mắt một chút nhé','Có bạn ở đây vui ghê ♥','Duỗi vai một cái nào~'][Math.random()*5|0],3200)}
 if(D.s<35&&now>nextHun){nextHun=now+30000;say('Bụng réo rồi…',2600);beep(120,.25);sy.v-=.04}}
if(now>nextDec){nextDec=now+60000;D.s=Math.max(15,D.s-.8);D.j=Math.max(20,D.j-.5)}
if(now>nextSave){nextSave=now+10000;sv()}
bg();
bar(14,22,D.s,'🍙');bar(150,22,D.j,'💗');
drawGirl(now);
if(eating){var f=FOODS[eating.i],t=Math.min(1,(now-eating.start)/350),fx=eating.x+(200-eating.x)*t,fy=eating.y+(MY-eating.y)*t,shr=Math.max(.2,1-(now-eating.start)/1500);if(t<1||now-eating.start<1500){x.font=(44*shr)+'px serif';x.textAlign='center';x.textBaseline='middle';x.fillText(f[0],fx,fy)}}
if(drag){x.font='48px serif';x.textAlign='center';x.textBaseline='middle';x.fillText(FOODS[drag.i][0],drag.x,drag.y-6)}
if(stroking&&lp){x.save();x.translate(lp[0],lp[1]-24);x.rotate(Math.sin(Date.now()/110)*.2);x.font='54px sans-serif';x.textAlign='center';x.textBaseline='middle';x.fillText('✋',0,0);x.restore()}
parts();bubbleDraw()});
var _s=stop;stop=function(){_s&&_s();sv();window.removeEventListener('pointermove',wmove);window.removeEventListener('pointerup',wup)};
say('Chào bạn! Mình là Mầm 🌱',3000)}
