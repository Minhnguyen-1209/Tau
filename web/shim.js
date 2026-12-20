// Bản web của Tau: thay cầu nối Electron (tauDesk) bằng localStorage để chạy và kiểm tra thử trong trình duyệt.
(function(){
var L=function(k,d){try{var v=localStorage.getItem('tauweb_'+k);return v?JSON.parse(v):d}catch(e){return d}};
var S=function(k,v){try{localStorage.setItem('tauweb_'+k,JSON.stringify(v))}catch(e){}};
var P=function(v){return Promise.resolve(v)};
var pageEl=null;
window.tauDesk={
 platform:'web',
 licStatus:function(){return P({s:'ok',daysLeft:99999})},
 licActivate:function(){return P({s:'ok',daysLeft:99999})},
 usage:function(){return P({supported:false})},
 usageReset:function(){return P(true)},
 settings:function(){return P(L('set',{autostart:false,tray:false}))},
 setSettings:function(s){S('set',s);return P(true)},
 info:function(){return P({version:'web',owner:'Nguyễn Tuấn Minh',email:'ripminh1209@gmail.com',year:'2026',cfg:{notice:'',disabled:[],disabledMessage:''},status:{s:'ok',daysLeft:99999}})},
 openMail:function(){location.href='mailto:ripminh1209@gmail.com'},
 fullscreen:function(on){try{if(on)document.documentElement.requestFullscreen&&document.documentElement.requestFullscreen();else if(document.fullscreenElement)document.exitFullscreen()}catch(e){}return P(true)},
 rules:function(){return P({supported:false,rules:L('rules',[]),cd:L('cd',{wait:30,open:300}),used:{},opens:{},known:[]})},
 rulesSet:function(r){S('rules',r);return P(r)},
 cdSet:function(v){S('cd',v);return P(true)},
 blockDone:function(){return P(true)},blockLeave:function(){return P(true)},
 onPill:function(){},
 updCheck:function(){return P({})},updInstall:function(){return P({ok:false,msg:'Bản web luôn là bản mới nhất.'})},
 onUpd:function(f){setTimeout(function(){f({available:false,current:0})},50)},
 logGet:function(){return P('(bản web: không có nhật ký riêng, xem Console của trình duyệt)')},
 logOpen:function(){return P(true)}
};
})();
