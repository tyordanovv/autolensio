// Bulgarian formatting helpers. Dates in the demo are day offsets from today, so the
// sample data never looks stale whenever the demo is opened.

const WD = ["нд", "пн", "вт", "ср", "чт", "пт", "сб"]
const WD_LONG = ["неделя", "понеделник", "вторник", "сряда", "четвъртък", "петък", "събота"]
const MON = ["яну", "фев", "мар", "апр", "май", "юни", "юли", "авг", "сеп", "окт", "ное", "дек"]
const MON_LONG = ["януари", "февруари", "март", "април", "май", "юни", "юли", "август", "септември", "октомври", "ноември", "декември"]

export function startOfToday() {
  const d = new Date()
  d.setHours(0, 0, 0, 0)
  return d
}

export function dayAt(offset: number) {
  const d = startOfToday()
  d.setDate(d.getDate() + offset)
  return d
}

/** "14 дек" */
export function fmtDay(offset: number) {
  const d = dayAt(offset)
  return `${d.getDate()} ${MON[d.getMonth()]}`
}

/** "пн, 14 дек" */
export function fmtDayWd(offset: number) {
  const d = dayAt(offset)
  return `${WD[d.getDay()]}, ${d.getDate()} ${MON[d.getMonth()]}`
}

export function weekday(offset: number, long = false) {
  const d = dayAt(offset)
  return (long ? WD_LONG : WD)[d.getDay()]
}

export function dayNum(offset: number) {
  return dayAt(offset).getDate()
}

export function monthShort(offset: number) {
  return MON[dayAt(offset).getMonth()]
}

/** "Петък, 11 декември" */
export function fmtToday() {
  const d = startOfToday()
  const w = WD_LONG[d.getDay()]
  return `${w[0].toUpperCase()}${w.slice(1)}, ${d.getDate()} ${MON_LONG[d.getMonth()]}`
}

/** "14–17 дек" or "29 дек – 3 яну" */
export function fmtRange(a: number, b: number) {
  const da = dayAt(a)
  const db = dayAt(b)
  if (a === b) return fmtDay(a)
  if (da.getMonth() === db.getMonth()) return `${da.getDate()}–${db.getDate()} ${MON[db.getMonth()]}`
  return `${da.getDate()} ${MON[da.getMonth()]} – ${db.getDate()} ${MON[db.getMonth()]}`
}

const nf = new Intl.NumberFormat("bg-BG", { maximumFractionDigits: 0 })
export function money(n: number) {
  return `${nf.format(n)} €`
}

export function ago(at: number, now: number) {
  const min = Math.max(0, Math.round((now - at) / 60000))
  if (min < 1) return "току-що"
  if (min < 60) return `преди ${min} мин`
  if (min < 24 * 60) return `преди ${Math.round(min / 60)} ч`
  if (min < 48 * 60) return "вчера"
  return `преди ${Math.floor(min / 1440)} дни`
}

export const carsLabel = (n: number) => (n === 1 ? "1 кола" : `${n} коли`)
export const spotsLabel = (n: number) => (n === 1 ? "1 свободно място" : `${n} свободни места`)
export const spotsWord = (n: number) => (n === 1 ? "свободно място" : "свободни места")
export const requestsWord = (n: number) => (n === 1 ? "заявка" : "заявки")
export const dealersWord = (n: number) => (n === 1 ? "автокъща" : "автокъщи")
export const tripsWord = (n: number) => (n === 1 ? "курс" : "курса")

/** "2 д 14 ч" / "5 ч 20 мин" / "12 мин" */
export function countdown(ms: number) {
  if (ms <= 0) return "сега"
  const min = Math.floor(ms / 60000)
  const d = Math.floor(min / 1440)
  const h = Math.floor((min % 1440) / 60)
  const m = min % 60
  if (d > 0) return `${d} д ${h} ч`
  if (h > 0) return `${h} ч ${m} мин`
  return `${m} мин`
}
