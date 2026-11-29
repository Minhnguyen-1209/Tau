// Nuôi cún: vẽ bằng canvas, không cần mạng, không dùng ảnh ngoài.
ST.pet=function(){dogGame()};
ST.img=ST.pet;
function dogGame(){
stFrame('Bơ, chú cún của bạn','<canvas id="c" width="400" height="520" style="touch-action:none"></canvas><div class="tray" id="tr"></div><button class="b w" id="ballb" style="width:100%;margin-top:6px">🎾 Ném bóng cho Bơ</button><div class="msg" style="font-size:13px;font-weight:normal;margin-top:6px">Xoa đầu · kéo đồ ăn vào miệng · chạm bụng · ném bóng</div>');
var c=document.getElementById('c'),x=c.getContext('2d');
var FOODS=[['🦴','Xương',22,5,'Gâu! Ngon quá!'],['🍖','Thịt',26,6,'Hùm hùm~'],['🍗','Đùi gà',20,6,'Thơm ghê!'],['🧀','Phô mai',10,8,'Thích nhất luôn!'],['🥛','Sữa',12,4,'Lém lém~'],['🥕','Cà rốt',8,3,'Giòn quá!']];
var D;try{D=JSON.parse(localStorage.getItem('tau_dog')||'null')}catch(e){}if(!D)D={s:60,j:60,t:Date.now()};
var hrs=Math.max(0,(Date.now()-D.t)/3600000);D.s=Math.max(15,D.s-hrs*8);D.j=Math.max(20,D.j-hrs*5);
function sv(){D.t=Date.now();try{localStorage.setItem('tau_dog',JSON.stringify(D))}catch(e){}}
function Sp(t,k,d){return{p:t,v:0,t:t,k:k||.16,d:d||.74}}function st(s){s.v+=(s.t-s.p)*s.k;s.v*=s.d;s.p+=s.v}
var sy=Sp(1),sx=Sp(1),rot=Sp(0),hop=Sp(0);
var ex='idle',exUntil=0,sleeping=false,lastAct=Date.now(),nextBlink=Date.now()+2000,blinkUntil=0,bubble=null,P=[],pk=null,stroking=false,sd=0,lp=null,look=[0,0],pokes=[],feeds=[],drag=null,eating=null,ball=null,nextChat=Date.now()+20000,nextHun=0,nextDec=Date.now()+60000,nextSave=Date.now()+10000,hk='poke';
function say(t,ms){bubble={t:t,until:Date.now()+(ms||2800)}}
function set(e,ms){ex=e;exUntil=Date.now()+ms}
function heart(px,py){P.push({k:'h',x:px,y:py,vx:(Math.random()-.5)*1.2,vy:-1.3-Math.random(),l:1})}
function crumb(px,py){for(var i=0;i<6;i++)P.push({k:'c',x:px,y:py,vx:(Math.random()-.5)*3,vy:-1-Math.random()*2,l:1})}
function wake(){if(sleeping){sleeping=false;set('surprise',700);say('Gâu? Mình dậy rồi!',1800);sy.v+=.06}lastAct=Date.now()}
var tr=document.getElementById('tr');
FOODS.forEach(function(f,i){var b=document.createElement('button');b.textContent=f[0];b.title=f[1];b.style.width='50px';
b.addEventListener('pointerdown',function(e){e.preventDefault();wake();var p=pos(e);drag={i:i,x:p[0],y:p[1],moved:0}});tr.appendChild(b)});
function pos(e){var r=c.getBoundingClientRect();return[(e.clientX-r.left)/r.width*400,(e.clientY-r.top)/r.height*520]}
var HX=200,HY=250,MY=292;
function inHead(p){return Math.hypot(p[0]-HX,p[1]-HY)<108}
function inBelly(p){return Math.abs(p[0]-200)<115&&p[1]>=340&&p[1]<445}
function mouthD(p){return Math.hypot(p[0]-200,p[1]-MY)}
document.getElementById('ballb').onclick=function(){wake();ball={x:30,y:400,vx:7,vy:-9,t:Date.now(),bn:0};beep(500,.08);say('Gâu gâu! Chơi thôi!',1800)};
c.addEventListener('pointerdown',function(e){var p=pos(e);try{c.setPointerCapture(e.pointerId)}catch(z){}wake();lp=p;
if(inHead(p)){stroking=true;sd=0;set('happy',900)}
else if(inBelly(p)){hk='poke';var n=Date.now();pokes=pokes.filter(function(t){return n-t<4000});pokes.push(n);sy.v-=.09;sx.v+=.05;set('happy',900);beep(650+Math.random()*250,.07);buzz(10);heart(200+(Math.random()-.5)*80,340);if(pokes.length>5)say('Hihi, nhột quá!',1600)}
else{pk=p}});
c.addEventListener('pointermove',function(e){var p=pos(e);pk=p;if(stroking&&lp){if(!inHead(p)){return}var d=Math.hypot(p[0]-lp[0],p[1]-lp[1]);sd+=d;lastAct=Date.now();rot.t=Math.max(-.1,Math.min(.1,(p[0]-200)/900));
if(sd>70){sd=0;heart(p[0]+(Math.random()-.5)*40,p[1]-30);D.j=Math.min(100,D.j+1.5);beep(180+Math.random()*40,.12);buzz(6);if(D.j>90&&Math.random()<.15)say('Sướng quá, cảm ơn bạn!',2200)}}lp=p});
function upC(){if(stroking){stroking=false;rot.t=0;sv()}lp=null}
c.addEventListener('pointerup',upC);c.addEventListener('pointercancel',upC);
function wmove(e){if(!drag)return;var p=pos(e);drag.moved+=Math.hypot(p[0]-drag.x,p[1]-drag.y);drag.x=p[0];drag.y=p[1];pk=p}
function wup(e){if(!drag)return;var d=drag;drag=null;var tap=d.moved<12;if(tap||mouthD([d.x,d.y])<90)feed(d.i,tap?null:[d.x,d.y]);else{P.push({k:'f',e:FOODS[d.i][0],x:d.x,y:d.y,vx:0,vy:0,l:1})}}
window.addEventListener('pointermove',wmove);window.addEventListener('pointerup',wup);
function feed(i,from){var n=Date.now();feeds=feeds.filter(function(t){return n-t<150000});
if(D.s>=96||feeds.length>=6){set('no',1600);rot.v+=.08;say('No rồi, cảm ơn nha!',2600);beep(250,.1);return}
feeds.push(n);eating={i:i,start:n,end:n+1500,ch:0,x:from?from[0]:200,y:from?from[1]:430};set('eat',1500)}
function finishEat(){hk='eat';var f=FOODS[eating.i];D.s=Math.min(100,D.s+f[2]);D.j=Math.min(100,D.j+f[3]);eating=null;set('happy',1800);say(f[4],2400);for(var k=0;k<3;k++)heart(200+(Math.random()-.5)*100,260);hop.v-=6;sv()}
function rr(a,b,w,h,r){x.beginPath();x.moveTo(a+r,b);x.arcTo(a+w,b,a+w,b+h,r);x.arcTo(a+w,b+h,a,b+h,r);x.arcTo(a,b+h,a,b,r);x.arcTo(a,b,a+w,b,r);x.closePath()}
function ell(a,b,rx,ry,r){x.beginPath();x.ellipse(a,b,rx,ry,r||0,0,7)}
function bar(px,py,v,ic){x.font='18px sans-serif';x.textAlign='left';x.textBaseline='middle';x.fillStyle='#1F2937';x.fillText(ic,px,py);x.fillStyle='#EFE6DE';rr(px+26,py-5,90,10,5);x.fill();x.fillStyle=v<30?'#EF4444':'#F59E0B';rr(px+26,py-5,Math.max(4,90*v/100),10,5);x.fill()}
function bg(){x.fillStyle='#EAF6E4';x.fillRect(0,0,400,520);x.fillStyle='#CFE8C4';x.fillRect(0,420,400,100);var g=x.createRadialGradient(200,452,10,200,452,170);g.addColorStop(0,'rgba(80,110,70,.25)');g.addColorStop(1,'rgba(80,110,70,0)');x.fillStyle=g;ell(200,452,170,28);x.fill()}
function face(now,eo){var E=sleeping?'sleep':ex,bl=now<blinkUntil,lx=look[0],ly=look[1];
[-1,1].forEach(function(s){var X=s*40,Y=-205;
 if(E=='happy'||E=='eat'&&eo<.3){x.strokeStyle='#2B2230';x.lineWidth=5;x.lineCap='round';x.beginPath();x.arc(X,Y+6,14,Math.PI*1.12,Math.PI*1.88);x.stroke()}
 else if(E=='sleep'||E=='no'||bl){x.strokeStyle='#2B2230';x.lineWidth=5;x.lineCap='round';x.beginPath();x.arc(X,Y-6,13,Math.PI*.12,Math.PI*.88);x.stroke()}
 else{var big=E=='surprise'?1.25:1;x.fillStyle='#2B2230';ell(X+lx*.4,Y+ly*.4,12*big,15*big);x.fill();x.fillStyle='#fff';ell(X+lx*.4-4,Y+ly*.4-6,4.5,5);x.fill()}});
// lông mày chấm
x.fillStyle='#B9772F';ell(-40,-232,6,4);x.fill();ell(40,-232,6,4);x.fill();
// mõm
x.fillStyle='#FFF1DC';x.strokeStyle='#D9A15E';x.lineWidth=3;ell(0,-168,50,36);x.fill();x.stroke();
x.fillStyle='#2B2230';ell(0,-186,14,10);x.fill();x.fillStyle='rgba(255,255,255,.6)';ell(-4,-189,4,2.5);x.fill();
x.strokeStyle='#2B2230';x.lineWidth=3.5;x.lineCap='round';x.beginPath();x.moveTo(0,-177);x.lineTo(0,-166);x.stroke();
if(E=='eat'){var o=Math.abs(Math.sin(now/110))*.9;x.fillStyle='#7A2E3C';ell(0,-156,16,4+o*13);x.fill();x.fillStyle='#F28B9B';ell(0,-150+o*4,9,5);x.fill()}
else if(E=='happy'||stroking){x.fillStyle='#7A2E3C';x.beginPath();x.arc(0,-168,18,.05*Math.PI,.95*Math.PI);x.closePath();x.fill();x.fillStyle='#F28B9B';ell(0,-152+Math.sin(now/120)*2,9,7);x.fill()}
else if(E=='surprise'||drag&&mouthD([drag.x,drag.y])<110){x.fillStyle='#7A2E3C';ell(0,-156,11,14);x.fill()}
else if(E=='no'){x.beginPath();x.moveTo(-9,-160);x.lineTo(9,-160);x.stroke()}
else{x.beginPath();x.arc(-7,-166,7,.1*Math.PI,.9*Math.PI);x.stroke();x.beginPath();x.arc(7,-166,7,.1*Math.PI,.9*Math.PI);x.stroke()}
x.fillStyle=(E=='happy'||E=='eat'||stroking)?'rgba(255,120,120,.55)':'rgba(255,140,140,.3)';ell(-72,-172,14,8);x.fill();ell(72,-172,14,8);x.fill()}
function drawDog(now){var br=Math.sin(now/(sleeping?900:620))*(sleeping?.022:.014),happy=(ex=='happy'||stroking||ball||eating);
x.save();x.translate(200,442+hop.p);x.rotate(rot.p*.5);x.scale(sx.p-br*.5,sy.p+br);x.lineJoin='round';
var body='#E8B26A',dark='#B9772F',line='#C58A44',light='#FFF1DC';
// đuôi vẫy
var tw=Math.sin(now/(happy?70:sleeping?1400:420))*(happy?.5:sleeping?.05:.18);
x.save();x.translate(92,-70);x.rotate(-.6+tw);x.fillStyle=body;x.strokeStyle=line;x.lineWidth=4;ell(26,-14,34,15,-.3);x.fill();x.stroke();x.restore();
// thân
x.fillStyle=body;x.strokeStyle=line;x.lineWidth=5;ell(0,-62,98,66);x.fill();x.stroke();
x.fillStyle=light;ell(0,-48,58,44);x.fill();
// chân
[-1,1].forEach(function(s){x.fillStyle=light;x.strokeStyle=line;x.lineWidth=4;ell(s*46,-10,24,15);x.fill();x.stroke();x.strokeStyle='#D9A15E';x.lineWidth=2.5;x.beginPath();x.moveTo(s*46-6,-6);x.lineTo(s*46-6,-14);x.moveTo(s*46+6,-6);x.lineTo(s*46+6,-14);x.stroke()});
// đầu
x.save();x.translate(0,0);
[-1,1].forEach(function(s){x.save();x.translate(s*84,-222);x.rotate(s*(.25+Math.sin(now/500+s)*.03)+(stroking?s*.15:0)+(sleeping?s*.2:0));x.fillStyle=dark;x.strokeStyle='#9B6224';x.lineWidth=4;ell(0,26,28,48);x.fill();x.stroke();x.restore()});
x.fillStyle=body;x.strokeStyle=line;x.lineWidth=5;x.beginPath();x.arc(0,-190,96,0,7);x.fill();x.stroke();
// đốm quanh mắt phải
x.fillStyle='rgba(185,119,47,.55)';ell(44,-208,30,28,.3);x.fill();
var eo=eating?Math.abs(Math.sin((now-eating.start)/110)):0;face(now,eo);x.restore();x.restore()}
function parts(){P.forEach(function(p){p.x+=p.vx;p.y+=p.vy;if(p.k=='h'){p.vy*=.99;p.l-=.012;x.globalAlpha=Math.max(0,p.l);x.font='26px sans-serif';x.textAlign='center';x.fillText('💗',p.x,p.y)}
else if(p.k=='c'){p.vy+=.18;p.l-=.03;x.globalAlpha=Math.max(0,p.l);x.fillStyle='#D9A15E';ell(p.x,p.y,3,3);x.fill()}
else if(p.k=='z'){p.l-=.01;p.x+=Math.sin(p.l*8)*.3;x.globalAlpha=Math.max(0,p.l);x.fillStyle='#6B7280';x.font='bold '+(16+(1-p.l)*14)+'px sans-serif';x.textAlign='center';x.fillText('Z',p.x,p.y)}
else if(p.k=='f'){p.vy+=.5;p.l-=.02;x.globalAlpha=Math.max(0,p.l);x.font='44px serif';x.textAlign='center';x.textBaseline='middle';x.fillText(p.e,p.x,Math.min(p.y,470));if(p.y>470)p.vy=0}
x.globalAlpha=1});P=P.filter(function(p){return p.l>0})}
function bubbleDraw(){if(!bubble)return;var n=Date.now();if(n>bubble.until){bubble=null;return}var a=Math.min(1,(bubble.until-n)/300);x.globalAlpha=a;x.font='bold 16px sans-serif';x.textAlign='center';var w=x.measureText(bubble.t).width+26;x.fillStyle='#fff';x.strokeStyle='#E5D5C5';x.lineWidth=2;rr(200-w/2,46,w,34,17);x.fill();x.stroke();x.fillStyle='#1F2937';x.textBaseline='middle';x.fillText(bubble.t,200,63);x.globalAlpha=1}
loop(function(){var now=Date.now();
[sy,sx,rot,hop].forEach(st);
if(!stroking){sy.t=1;sx.t=1}
if(now>exUntil&&!eating)ex='idle';
if(!sleeping&&now-lastAct>50000&&!eating&&!ball){sleeping=true;say('Zzz…',1500)}
if(sleeping&&Math.random()<.012)P.push({k:'z',x:270,y:200,vx:.3,vy:-.5,l:1});
if(!sleeping&&now>nextBlink){blinkUntil=now+130;nextBlink=now+2200+Math.random()*3500}
var tgt=ball?[Math.max(-8,Math.min(8,(ball.x-200)/22)),Math.max(-5,Math.min(5,(ball.y-250)/30))]:pk&&!sleeping?[Math.max(-8,Math.min(8,(pk[0]-200)/22)),Math.max(-5,Math.min(5,(pk[1]-250)/30))]:[0,0];look[0]+=(tgt[0]-look[0])*.12;look[1]+=(tgt[1]-look[1])*.12;
if(eating){var el=now-eating.start;if(Math.floor(el/300)>eating.ch){eating.ch++;sy.v-=.05;sx.v+=.03;beep(260+Math.random()*120,.04);crumb(200,MY+13);buzz(5)}if(now>=eating.end)finishEat()}
if(ball){lastAct=now;ball.vy+=.55;ball.x+=ball.vx;ball.y+=ball.vy;if(ball.y>440){ball.y=440;ball.vy*=-.62;ball.vx*=.85;ball.bn++;beep(300,.04);if(ball.bn<4&&Math.random()<.9)hop.v-=5}if(ball.x>410||ball.bn>=5||now-ball.t>4500){ball=null;set('happy',1800);hk='eat';say('Gâu! Bơ bắt được bóng rồi!',2400);D.j=Math.min(100,D.j+6);D.s=Math.max(15,D.s-2);hop.v-=7;for(var k=0;k<3;k++)heart(200+(Math.random()-.5)*100,260);sv()}}
if(!sleeping&&!eating&&!stroking&&!drag&&!ball){if(now>nextChat){nextChat=now+30000+Math.random()*25000;say(['Hôm nay bạn học được gì rồi?','Nhớ uống nước nhé 💧','Nghỉ mắt một chút nha','Gâu gâu! Chơi với mình đi','Mình thích đi dạo lắm'][Math.floor(Math.random()*5)],2800)}
 if(D.s<35&&now>nextHun){nextHun=now+30000;say('Bụng réo rồi…',2600);beep(120,.25);sy.v-=.04}}
if(now>nextDec){nextDec=now+60000;D.s=Math.max(15,D.s-.8);D.j=Math.max(20,D.j-.5)}
if(now>nextSave){nextSave=now+10000;sv()}
bg();bar(14,22,D.s,'🍖');bar(150,22,D.j,'💗');
drawDog(now);
if(ball){x.fillStyle='#C6E23A';x.strokeStyle='#8FA51F';x.lineWidth=3;ell(ball.x,ball.y,15,15);x.fill();x.stroke();x.strokeStyle='#fff';x.lineWidth=2;x.beginPath();x.arc(ball.x-14,ball.y,12,-.9,.9);x.stroke()}
if(eating){var f=FOODS[eating.i],t=Math.min(1,(now-eating.start)/350),fx=eating.x+(200-eating.x)*t,fy=eating.y+(MY-eating.y)*t,shr=Math.max(.2,1-(now-eating.start)/1500);if(t<1||now-eating.start<1500){x.font=Math.round(44*shr)+'px serif';x.textAlign='center';x.textBaseline='middle';x.fillText(f[0],fx,fy)}}
if(drag){x.font='48px serif';x.textAlign='center';x.textBaseline='middle';x.fillText(FOODS[drag.i][0],drag.x,drag.y-6)}
if(stroking&&lp){x.save();x.translate(lp[0],lp[1]-24);x.rotate(Math.sin(Date.now()/110)*.2);x.font='54px sans-serif';x.textAlign='center';x.textBaseline='middle';x.fillText('✋',0,0);x.restore()}
parts();bubbleDraw()});
var _s=stop;stop=function(){_s&&_s();sv();window.removeEventListener('pointermove',wmove);window.removeEventListener('pointerup',wup)};
say('Gâu! Chào bạn, mình là Bơ 🐶',3000)}
