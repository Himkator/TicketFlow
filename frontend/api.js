import {useEffect,useState} from 'react'

export async function request(path,body,key){
  const response=await fetch(path,{
    method:body===undefined?'GET':'POST',
    signal:AbortSignal.timeout(9000),
    headers:{...(body?{'Content-Type':'application/json'}:{}),...(key?{'Idempotency-Key':key}:{})},
    body:body?JSON.stringify(body):undefined
  })
  const result=await response.json().catch(()=>null)
  if(!response.ok||result===null) throw Object.assign(new Error(result?.message||'Service unavailable. Check the Spring services.'),{status:response.status})
  return result
}

// Discard late responses when the user switches concert or booking.
export function useFeed(path,interval=1800){
  const [state,set]=useState({})
  const [revision,refresh]=useState(0)
  useEffect(()=>{
    if(!path)return
    let stopped=false, timer
    async function run(){
      try {
        const data=await request(path)
        if(!stopped)set({path,data})
      } catch(err) {
        if(!stopped)set(old=>({path,data:old.path===path?old.data:null,error:err.message}))
      }
      if(!stopped)timer=setTimeout(run,interval)
    }
    run()
    return ()=>{stopped=true;clearTimeout(timer)}
  },[path,interval,revision])
  return {...(state.path===path?state:{}),refresh:()=>refresh(x=>x+1)}
}
