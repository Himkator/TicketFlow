import {defineConfig} from 'vite'
import {Kafka,logLevel} from 'kafkajs'
import {randomUUID} from 'node:crypto'

// Local demo observer. It never shares offsets with the business services.
function observe(server) {
  const kafka = new Kafka({clientId:'ticketflow-observer',brokers:['127.0.0.1:29092'],logLevel:logLevel.ERROR})
  const reader = kafka.consumer({groupId:'web-'+randomUUID(),allowAutoTopicCreation:false})
  let connected=false, closed=false
  const events=[]
  reader.on(reader.events.GROUP_JOIN,()=>{connected=true})
  for(const type of ['CRASH','DISCONNECT','STOP']) reader.on(reader.events[type],()=>{connected=false})
  async function start() {
    try {
      await reader.connect()
      await reader.subscribe({topic:'ticketflow.events',fromBeginning:true})
      await reader.run({autoCommit:false,eachMessage:async({message})=>{
        try{
          const data=JSON.parse(message.value.toString())
          events.unshift({...data,offset:message.offset})
          if(events.length>500) events.pop()
        }catch{console.warn('Unreadable event at',message.offset)}
      }})
    } catch(err) {
      connected=false
      if(!closed) setTimeout(start,5000)
    }
  }
  server.middlewares.use('/trace',(req,res)=>{
    res.setHeader('Content-Type','application/json')
    res.setHeader('Cache-Control','no-store')
    res.end(JSON.stringify({connected,events}))
  })
  server.httpServer?.once('close',()=>{closed=true;reader.disconnect().catch(()=>{})})
  start()
}
const proxy=Object.fromEntries(['catalog','booking','payment','notification'].map((name,i)=>[
  '/api/'+name+'/',{target:'http://127.0.0.1:'+(28081+i),rewrite:path=>path.slice(name.length+5)}
]))
const local={host:'127.0.0.1',port:5173,strictPort:true,proxy}
export default defineConfig({server:local,preview:local,plugins:[{name:'event-observer',configureServer:observe,configurePreviewServer:observe}]})
