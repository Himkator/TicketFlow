const {performance}=require('node:perf_hooks');
(async()=>{
for(const concurrency of [1,8,16]){
 const start=performance.now(),latencies=[];let failed=0,reads=0;
 await Promise.all(Array.from({length:concurrency},async()=>{
 while(performance.now()-start<10000){
 const url=(reads++%5===0)?'http://127.0.0.1:28082/events/3/seats':'http://127.0.0.1:28081/events';
 const t=performance.now();
 try{const res=await fetch(url,{signal:AbortSignal.timeout(5000)});if(!res.ok || !(await res.json()).length)throw Error();latencies.push(performance.now()-t)}catch{failed++}
 }}));
 latencies.sort((a,b)=>a-b);
 console.log({concurrency,reads,failed,successPerSecond:latencies.length*1000/(performance.now()-start),p95:latencies[Math.ceil(.95*latencies.length)-1]})
}
})();
