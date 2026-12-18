import React,{useState,useEffect,useRef} from 'react'
import {createRoot} from 'react-dom/client'
import {Ticket,CalendarDays,MapPin,Radio,ChevronLeft,ChevronRight,ArrowRight,Plus,X,Check,Clock3,Copy,RefreshCw} from 'lucide-react'
import {useFeed,request} from './api'
import './style.css'

const money=n=>Number(n).toLocaleString('en-US')+' ₸'
const date=d=>new Date(d).toLocaleString('en-GB',{day:'numeric',month:'short',year:'numeric',hour:'2-digit',minute:'2-digit'})
const routes={
  ConcertCreated:'Catalog → Booking',BookingCreated:'Booking → Payment',
  PaymentSucceeded:'Payment → Booking',PaymentFailed:'Payment → Booking',
  BookingConfirmed:'Booking → Notification',BookingCancelled:'Booking → Notification',
  BookingExpired:'Booking → Payment + Notification',RefundRequested:'Booking → Payment',
  PaymentRefunded:'Payment → Notification'
}
function EventList({events}){
  return <div className="stream">{events.length?events.map(e=><details key={e.offset}>
    <summary><strong>{e.type}</strong><small>#{e.offset}</small></summary>
    <p>{routes[e.type]} · {date(e.occurredAt)}</p>
    <pre>{JSON.stringify(e,null,2)}</pre>
  </details>):<p>Waiting for Kafka messages…</p>}</div>
}

function Create({done,close}){
 const [error,setError]=useState(''),[busy,setBusy]=useState(false)
 async function submit(e){
   e.preventDefault()
   const data=Object.fromEntries(new FormData(e.target))
   data.price=Number(data.price)
   data.capacity=Number(data.capacity)
   data.startsAt=new Date(data.startsAt).toISOString()
   setBusy(true)
   try{const {id}=await request('/api/catalog/events',data);done({...data,id,starts_at:data.startsAt})}
   catch(err){setError(err.message);setBusy(false)}
 }
 return <div className="veil"><form className="modal" onSubmit={submit}>
   <div className="between"><h2>New concert</h2><button type="button" aria-label="Close" onClick={close} disabled={busy}><X/></button></div>
   <label>Concert title<input required name="title" placeholder="Midnight Sessions"/></label>
   <label>Venue<input required name="venue" placeholder="Almaty Hall"/></label>
   <label>Start time (local)<input required type="datetime-local" name="startsAt"/></label>
   <label>Ticket price in KZT<input required type="number" min="1" name="price" defaultValue="7500"/></label>
   <label>Seats<input required type="number" min="1" max="10000" name="capacity" defaultValue="60"/></label>
   {error&&<p role="alert">{error}</p>}
   <button className="primary" disabled={busy}>Create concert</button>
 </form></div>
}

function SeatMap({items,page,setPage,selected,select,locked}){
 const end=Math.ceil(items.length/60)
 const visible=items.slice(page*60,page*60+60)
 return <section className="panel">
  <div className="between"><h2>Choose a seat</h2>
   <div className="pages"><button aria-label="Previous seats" disabled={!page} onClick={()=>setPage(page-1)}><ChevronLeft/></button>
    {visible[0]?.seat}–{visible.at(-1)?.seat} of {items.length}
    <button aria-label="Next seats" disabled={page+1>=end} onClick={()=>setPage(page+1)}><ChevronRight/></button></div></div>
  <div className="stage">STAGE</div>
  <div className="map">{visible.map(s=><button key={s.seat} className={selected===s.seat?'selected':''} aria-pressed={selected===s.seat} disabled={locked||!s.available} aria-label={'Seat '+s.seat} onClick={()=>select(s.seat)}>{s.seat}</button>)}</div>
  <div className="legend"><span>Available</span><span>Selected</span><span>Unavailable</span></div>
 </section>
}

function Checkout({concert,b,refresh,reset,feed}){
 const payment=useFeed('/api/payment/payments/'+b.id)
 const notices=useFeed('/api/notification/notifications/'+b.id)
 const [busy,setBusy]=useState(false),[error,setError]=useState(''),[now,tick]=useState(Date.now()),[copied,copy]=useState(false)
 useEffect(()=>{const t=setInterval(()=>tick(Date.now()),1000);return ()=>clearInterval(t)},[])
 const seconds=Math.max(0,Math.ceil((Date.parse(b.expires_at)-now)/1000))
 const state=payment.data?.[0]?.status
 const pending=b.status==='PENDING'
 async function pay(success){
  setBusy(true)
  try{await request('/api/payment/payments/'+b.id+'?success='+success,null);setError('')}
  catch(e){setError(e.message)}
  finally{payment.refresh();refresh();setBusy(false)}
 }
 return <div className="columns">
  <section className="panel">
   <div className="between"><h2>{({PENDING:'Seat on hold',CONFIRMED:'Booking confirmed',CANCELLED:'Booking cancelled',EXPIRED:'Hold expired'})[b.status]}</h2><Ticket/></div>
   <p>{b.customer} · Seat {b.seat} · {money(b.amount)}</p>
   <button className="id" onClick={async()=>{await navigator.clipboard.writeText(b.id);copy(true)}}>{b.id}{copied?<Check/>:<Copy/>}</button>
   {pending&&<><h3><Clock3/> {Math.floor(seconds/60)}:{String(seconds%60).padStart(2,'0')} remaining</h3>
   {state==='PENDING'&&seconds>0?<><p>Simulated payment. No money will be charged.</p>
    <button className="primary" disabled={busy} onClick={()=>pay(true)}>Approve payment <ArrowRight/></button>
    <button className="decline" disabled={busy} onClick={()=>pay(false)}>Decline payment</button></>:<p>{!seconds?'Waiting for release…':state?'Processing payment result…':'Waiting for Payment to receive BookingCreated…'}</p>}</>}
   <p>Payment · {state||'Waiting'}</p>
   {notices.data?.map(n=><p className="notice" key={n.event_id}>{n.message}</p>)}
   {!pending&&!notices.data?.length&&<p>Waiting for notification…</p>}
   {(error||payment.error||notices.error)&&<p role="alert">{error||payment.error||notices.error}</p>}
   <button className="back" onClick={reset}><ChevronLeft/> {pending?'Back to seats (hold stays active)':'Book another seat'}</button>
  </section>
  <section className="panel"><h2><Radio/> Booking events</h2><p>Kafka messages for this booking, latest first</p>
  <EventList events={feed.filter(e=>e.bookingId===b.id)}/></section>
 </div>
}

function App(){
 const catalog=useFeed('/api/catalog/events',4500),trace=useFeed('/trace')
 const [extra,setExtra]=useState([]),[id,setId]=useState(null),[mode,setMode]=useState('Concerts')
 const [creating,create]=useState(false),[page,setPage]=useState(0),[seat,select]=useState(null)
 const [name,setName]=useState(localStorage.customer||'Ada'),[search,setSearch]=useState(localStorage.customer||'Ada')
 const [active,setActive]=useState(localStorage.currentBooking||''),[error,setError]=useState(''),[busy,setBusy]=useState(false)
 const retry=useRef({})
 const booking=useFeed(active?'/api/booking/bookings/'+active:null)
 const history=useFeed(mode==='My bookings'&&search?'/api/booking/customers/'+encodeURIComponent(search)+'/bookings':null)
 const concerts=[...(catalog.data||[]),...extra.filter(c=>!catalog.data?.some(v=>v.id===c.id))]
 const current=active?booking.data?.concert:id
 const concert=concerts.find(c=>c.id===current)||(!current?(concerts.find(c=>c.id===1)||concerts[0]):null)
 const seats=useFeed(concert&&!active&&mode==='Concerts'?'/api/booking/events/'+concert.id+'/seats':null,3000)
 const items=seats.data||[],selected=items.find(s=>s.seat===seat&&s.available)
 const feed=trace.data?.events||[]
 function open(key){localStorage.currentBooking=key;setActive(key);setMode('Concerts');setError('');select(null)}
 function change(n){open('');setId(n);setPage(0)}
 async function reserve(e){
  e.preventDefault()
  if(!selected||!name.trim()||busy)return
  const data={customer:name.trim(),seat,concert:concert.id}
  const fingerprint=JSON.stringify(data)
  if(retry.current.body!==fingerprint) retry.current={body:fingerprint,key:crypto.randomUUID()}
  setBusy(true);setError('')
  try{
    const result=await request('/api/booking/bookings',data,retry.current.key)
    localStorage.customer=data.customer;setSearch(data.customer);open(result.id);retry.current={}
  }catch(err){
    if(err.status===409){setError('Another buyer holds this seat. Choose another.');select(null);seats.refresh();retry.current={}}
    else setError(err.message)
  }finally{setBusy(false)}
 }
 return <>
 <header><div className="wrap bar"><div className="brand"><Ticket/>TicketFlow</div>
 <nav>{['Concerts','My bookings','Event log'].map(t=><button key={t} className={mode===t?'on':''} onClick={()=>setMode(t)}>{t}</button>)}</nav>
 <span className={trace.data?.connected&&!trace.error?'live':'offline'}>{trace.data?.connected&&!trace.error?'Kafka live':'Kafka offline'}</span></div></header>
 <main className="wrap">
 {mode==='Concerts'?<>
 <div className="between toolbar"><h1>{active?'Your booking':'Concerts'}</h1>
 {!active&&<button className="add" onClick={()=>create(true)}><Plus/> New concert</button>}</div>
 {catalog.error&&<p role="alert">Catalog unavailable. {catalog.error}</p>}
 {concert&&<section className="hero">
 <div className="eyebrow">CONCERT #{concert.id} &nbsp; / &nbsp; {concert.capacity} SEATS</div>
 <h2>{concert.title}</h2>
 <div className="meta"><span><CalendarDays/>{date(concert.starts_at)}</span><span><MapPin/>{concert.venue}</span></div>
 {!active&&<select aria-label="Switch concert" disabled={busy} value={concert.id} onChange={e=>change(Number(e.target.value))}>{concerts.map(c=><option key={c.id} value={c.id}>#{c.id} · {c.title}</option>)}</select>}
 </section>}
 {active?booking.data?<Checkout key={active} b={booking.data} concert={concert} refresh={booking.refresh} reset={()=>change(booking.data.concert)} feed={feed}/>:<p>{booking.error||'Loading booking…'} <button onClick={()=>change(null)}>Back to concerts</button></p>:
 !concert?<p>{catalog.data?'No upcoming concerts. Create one above.':'Loading concerts…'}</p>:
 !items.length?<p>{seats.error||'Waiting for seat inventory…'} <button onClick={()=>seats.refresh()}><RefreshCw/> Refresh</button></p>:
 <div className="columns"><SeatMap items={items} page={page} setPage={n=>{setPage(n);select(null)}} selected={selected?.seat} select={n=>{select(n);setError('')}} locked={busy}/>
 <form className="panel checkout" onSubmit={reserve}><h2><Ticket/> Reservation</h2>
 <label>Customer name<input maxLength="100" required disabled={busy} value={name} onChange={e=>setName(e.target.value)}/></label>
 <div className="between row">Seat<strong>{selected?'#'+seat:'Select a seat'}</strong></div>
 <div className="between total">Price<strong>{money(concert.price)}</strong></div>
 {(error||seats.error||seat&&!selected)&&<p role="alert">{error||seats.error||'That seat is no longer available.'}</p>}
 <button className="primary" disabled={!selected||!name.trim()||busy||!!seats.error}>{busy?'Reserving…':'Reserve seat'}<ArrowRight/></button>
 <p className="hint"><Clock3/> Hold for up to 5 minutes</p></form></div>}
 </>:mode==='My bookings'?<>
 <h1>My bookings</h1><form className="lookup" onSubmit={e=>{e.preventDefault();setSearch(e.target.customer.value.trim());history.refresh()}}>
 <input aria-label="Customer name" name="customer" defaultValue={search} placeholder="Customer name" required/><button className="primary">Find bookings</button></form>
 <section className="panel">{history.data?.map(b=><button className="record" key={b.id} onClick={()=>open(b.id)}><Ticket/><strong>{concerts.find(c=>c.id===b.concert)?.title||'Concert #'+b.concert}</strong><span>Seat {b.seat}</span><span>{date(b.created_at)}</span><b>{b.status}</b><ChevronRight/></button>)}
 {!history.data?.length&&<p>{history.error||'No bookings to display.'}</p>}</section></>:<>
 <h1>Event log</h1><section className="panel"><h2><Radio/> ticketflow.events</h2>
 <p>Latest 500 messages, newest first. Open a message to inspect its JSON and Kafka offset.</p>
 <EventList events={feed}/></section></>}
 </main>
 {creating&&<Create close={()=>create(false)} done={c=>{setExtra(list=>[...list,c]);create(false);change(c.id)}}/>}
 </>
}
createRoot(document.getElementById('root')).render(<App/>)
