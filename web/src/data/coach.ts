/*
 * Money Coach (Premium): recommendations from how the person actually spends, said so they can act on them.
 * Each one says what was noticed (why), one thing to try, and, where it can be counted, what it frees up a month.
 * Things already going well are named too: knowing what works is half of keeping it.
 * Plain functions over the core's figures; the Android app's Coach.kt has the same rules and the same test numbers.
 */
import { compute, dateAdd, ymAdd, type MonthView } from './budget'
import { daysBetween, sum, txOf, type Tx } from './insights'
import { live, num, str, type Snapshot } from './store'
import { L } from '../app/lang'

export type CoachGo = 'budget' | 'add' | 'insights'
export interface Tip {
  id: string
  /** 'tip' = something to try; 'strength' = something already working. */
  kind: 'tip' | 'strength'
  title: string
  why: string
  action: string
  /** What it frees up a month, when that can be counted. */
  saving: number | null
  go: CoachGo | null
}

type Money = (v: number) => string
type Names = { kes: Money; cat: (id: string) => string; date: (iso: string) => string }

const MIN_DAYS = 14
const r100 = (v: number) => Math.round(v / 100) * 100
const f100 = (v: number) => Math.floor(v / 100) * 100
const dow = (d: string) => new Date(`${d}T00:00:00Z`).getUTCDay()

export interface CoachResult {
  tips: Tip[]
  /** Days of records the patterns were read from (up to 8 weeks). */
  dataDays: number
  /** Total of the savings that could be counted, a month. */
  canFree: number
}

export function coach(s: Snapshot, today: string, n: Names): CoachResult {
  const all = txOf(s).filter((t) => t.date <= today)
  const cur = compute(s, today).currentMonth
  const past = [1, 2, 3].map((k) => ymAdd(cur, -k))
  const view = compute(s, today, past)
  const c = view.months[cur]
  const done = past.map((ym) => view.months[ym]).filter((m): m is MonthView => m != null)
  const first = all.reduce<string | null>((a, t) => (a == null || t.date < a ? t.date : a), null)
  const from = first == null ? today : first > dateAdd(today, -55) ? first : dateAdd(today, -55)
  const dataDays = first == null ? 0 : daysBetween(from, today)
  const win = all.filter((t) => t.date >= from)
  const tips: Tip[] = []

  // ---- Keep recording: everything below is only as true as the records
  const last = all.reduce<string | null>((a, t) => (a == null || t.date > a ? t.date : a), null)
  if (last != null && daysBetween(last, today) - 1 >= 3) {
    tips.push({
      id: 'record', kind: 'tip', saving: null, go: 'add',
      title: L('Record as you go', 'Rekodi unapotumia'),
      why: L(`Nothing recorded since ${n.date(last)}. Safe to spend is only as true as your records.`,
        `Hakuna kilichorekodiwa tangu ${n.date(last)}. Salama kutumia ni sahihi kama rekodi zako tu.`),
      action: L('Add each purchase when you pay: it takes a few seconds.', 'Ongeza kila ununuzi unapolipa: inachukua sekunde chache.'),
    })
  }

  if (dataDays < MIN_DAYS) {
    tips.push({
      id: 'learning', kind: 'tip', saving: null, go: 'add',
      title: L('Your coach is getting to know you', 'Kocha wako anakufahamu'),
      why: L(`Patterns show after two weeks of records. ${dataDays === 0 ? 'Nothing is recorded yet.' : `You have ${dataDays} ${dataDays === 1 ? 'day' : 'days'} so far.`}`,
        `Mienendo huonekana baada ya wiki mbili za rekodi. ${dataDays === 0 ? 'Bado hakuna kilichorekodiwa.' : `Una siku ${dataDays} hadi sasa.`}`),
      action: L('Keep recording every purchase and your first recommendations appear here.', 'Endelea kurekodi kila ununuzi na mapendekezo yako ya kwanza yataonekana hapa.'),
    })
  } else {
    weekend(win, from, today, n, tips)
    smallBuys(win, dataDays, n, tips)
    paydayWeek(all, done, tips)
    limits(done, n, tips)
    noSpend(all, first!, today, tips)
  }
  savings(c, n, tips)
  loans(s, c, n, tips)

  const order = (t: Tip) => (t.id === 'record' ? 0 : t.id === 'learning' ? 1 : t.kind === 'tip' ? 2 : 3)
  tips.sort((a, b) => order(a) - order(b) || (b.saving ?? 0) - (a.saving ?? 0))
  return { tips, dataDays, canFree: tips.reduce((a, t) => a + (t.kind === 'tip' ? t.saving ?? 0 : 0), 0) }
}

/** Weekends: a day's spending on Saturday and Sunday against a weekday's, over the last 8 weeks. */
function weekend(win: Tx[], from: string, today: string, n: Names, out: Tip[]) {
  let we = 0, wd = 0, weDays = 0, wdDays = 0
  for (let d = from; d <= today; d = dateAdd(d, 1)) (dow(d) === 0 || dow(d) === 6 ? weDays++ : wdDays++)
  for (const t of win) (dow(t.date) === 0 || dow(t.date) === 6 ? (we += t.amount) : (wd += t.amount))
  if (weDays < 2 || wdDays < 5) return
  const weAvg = we / weDays, wdAvg = wd / wdDays
  if (weAvg < 1.5 * wdAvg || weAvg - wdAvg < 100) return
  const saving = r100(((weAvg - wdAvg) / 2) * 8.67)
  out.push({
    id: 'weekend', kind: 'tip', saving, go: 'insights',
    title: L('Weekends cost you more', 'Wikendi zinakugharimu zaidi'),
    why: L(`You spend about ${n.kes(weAvg)} a day on weekends, against ${n.kes(wdAvg)} on weekdays.`,
      `Unatumia takriban ${n.kes(weAvg)} kwa siku wikendi, dhidi ya ${n.kes(wdAvg)} siku za kazi.`),
    action: L(`Decide on a weekend amount before Saturday. Meeting your weekdays halfway frees about ${n.kes(saving)} a month.`,
      `Amua kiasi cha wikendi kabla ya Jumamosi. Ukikaribia nusu ya siku za kazi, utaokoa takriban ${n.kes(saving)} kwa mwezi.`),
  })
}

/** Many small purchases (under KES 200) that add up. */
function smallBuys(win: Tx[], dataDays: number, n: Names, out: Tip[]) {
  const small = win.filter((t) => t.amount < 200)
  const perMonth = (sum(small) / dataDays) * 30.4
  if (small.length < 15 || perMonth < 1000) return
  const byCat: Record<string, number> = {}
  for (const t of small) byCat[t.catId] = (byCat[t.catId] ?? 0) + t.amount
  const top = Object.entries(byCat).sort((a, b) => b[1] - a[1])[0][0]
  const saving = r100(perMonth * 0.25)
  const weeks = Math.round(dataDays / 7)
  out.push({
    id: 'small', kind: 'tip', saving, go: 'insights',
    title: L('Small buys add up', 'Manunuzi madogo yanaongezeka'),
    why: L(`${small.length} purchases under KES 200 in the last ${weeks} weeks: about ${n.kes(r100(perMonth))} a month, mostly ${n.cat(top)}.`,
      `Manunuzi ${small.length} chini ya KES 200 katika wiki ${weeks} zilizopita: takriban ${n.kes(r100(perMonth))} kwa mwezi, mengi ni ${n.cat(top)}.`),
    action: L(`Skipping one in four frees about ${n.kes(saving)} a month.`, `Ukiacha moja kati ya manne, utaokoa takriban ${n.kes(saving)} kwa mwezi.`),
  })
}

/** The first week after payday, against the rest of the month, in the last finished months. */
function paydayWeek(all: Tx[], done: MonthView[], out: Tip[]) {
  const ratios: number[] = []
  let months = 0
  for (const m of done) {
    const tx = all.filter((t) => t.date >= m.start && t.date <= m.end)
    if (!tx.length || m.days <= 7) continue
    months++
    const firstWeek = sum(tx.filter((t) => t.date <= dateAdd(m.start, 6)))
    const rest = sum(tx) - firstWeek
    const ratio = firstWeek / 7 / Math.max(1, rest / (m.days - 7))
    if (firstWeek >= 500 && ratio >= 1.6) ratios.push(ratio)
  }
  if (ratios.length < 2) return
  const x = (ratios.reduce((a, b) => a + b, 0) / ratios.length).toFixed(1)
  out.push({
    id: 'payday', kind: 'tip', saving: null, go: 'budget',
    title: L('Payday week runs hot', 'Wiki ya mshahara inatumia sana'),
    why: L(`In ${ratios.length} of your last ${months} months you spent ${x}× as much a day in the week after payday as in the rest of the month.`,
      `Katika miezi ${ratios.length} kati ya ${months} iliyopita ulitumia mara ${x} zaidi kwa siku wiki baada ya mshahara kuliko mwezi uliobaki.`),
    action: L('Give payday treats their own line in Budget, so the end of the month isn\'t short.', 'Weka zawadi za mshahara kama mstari wake kwenye Bajeti, ili mwisho wa mwezi usipungukiwe.'),
  })
}

/** Limits that keep going over, and limits with room to spare, in the last finished months. */
function limits(done: MonthView[], n: Names, out: Tip[]) {
  const ids = [...new Set(done.flatMap((m) => m.cats.map((x) => x.catId)))]
  for (const id of ids) {
    const rows = done.map((m) => m.cats.find((x) => x.catId === id)).filter((x) => x != null && x.limit > 0)
    if (rows.length < 2) continue
    const avgSpent = rows.reduce((a, x) => a + x!.spent, 0) / rows.length
    const avgLimit = rows.reduce((a, x) => a + x!.limit, 0) / rows.length
    const over = rows.filter((x) => x!.spent > x!.limit)
    if (over.length >= 2) {
      const by = over.reduce((a, x) => a + (x!.spent - x!.limit), 0) / over.length
      out.push({
        id: `over-${id}`, kind: 'tip', saving: null, go: 'budget',
        title: L(`${n.cat(id)} goes over most months`, `${n.cat(id)} inazidi karibu kila mwezi`),
        why: L(`Over its limit in ${over.length} of the last ${rows.length} months, by about ${n.kes(by)} each time.`,
          `Imezidi kikomo katika miezi ${over.length} kati ya ${rows.length} iliyopita, kwa takriban ${n.kes(by)} kila mara.`),
        action: L(`A limit you can keep beats one you can't: set ${n.cat(id)} to ${n.kes(r100(avgSpent))}, your usual, and trim a limit with room.`,
          `Kikomo unachoweza kufuata ni bora: weka ${n.cat(id)} kuwa ${n.kes(r100(avgSpent))}, kiasi chako cha kawaida, na upunguze kikomo chenye nafasi.`),
      })
    } else if (rows.every((x) => x!.spent <= 0.7 * x!.limit) && avgLimit - avgSpent >= 300) {
      const room = f100(avgLimit - avgSpent)
      out.push({
        id: `room-${id}`, kind: 'tip', saving: room, go: 'budget',
        title: L(`Room in ${n.cat(id)}`, `Nafasi kwenye ${n.cat(id)}`),
        why: L(`You've used about ${Math.round((avgSpent / avgLimit) * 100)}% of its limit in each of the last ${rows.length} months.`,
          `Umetumia takriban ${Math.round((avgSpent / avgLimit) * 100)}% ya kikomo chake katika kila mwezi kati ya ${rows.length} iliyopita.`),
        action: L(`Move ${n.kes(room)} a month from it to savings.`, `Hamisha ${n.kes(room)} kwa mwezi kutoka humo kwenda akiba.`),
      })
    }
  }
}

/** Days with nothing spent, in the last 4 weeks before today. */
function noSpend(all: Tx[], first: string, today: string, out: Tip[]) {
  const start = first > dateAdd(today, -28) ? first : dateAdd(today, -28)
  const end = dateAdd(today, -1)
  if (start > end) return
  const total = daysBetween(start, end)
  if (total < 14) return
  const spentOn = new Set(all.filter((t) => t.date >= start && t.date <= end && t.amount > 0).map((t) => t.date))
  const free = total - spentOn.size
  if (free / total >= 0.25) {
    out.push({
      id: 'nospend', kind: 'strength', saving: null, go: null,
      title: L(`${free} no-spend days lately`, `Siku ${free} bila matumizi hivi karibuni`),
      why: L(`Out of the last ${total} days. Days with nothing spent are what give your budget room.`,
        `Kati ya siku ${total} zilizopita. Siku bila matumizi ndizo zinazoipa bajeti yako nafasi.`),
      action: L('Keep them coming.', 'Endelea hivyo.'),
    })
  } else {
    out.push({
      id: 'nospend', kind: 'tip', saving: null, go: null,
      title: L('Try a no-spend day each week', 'Jaribu siku moja bila matumizi kila wiki'),
      why: L(`You spent something on ${spentOn.size} of the last ${total} days.`, `Ulitumia kitu katika siku ${spentOn.size} kati ya ${total} zilizopita.`),
      action: L('Pick one day a week, plan around it, and see what it leaves you.', 'Chagua siku moja kwa wiki, jipange, na uone inakuachia nini.'),
    })
  }
}

/** Paying yourself first: savings against what's left after bills. */
function savings(c: MonthView, n: Names, out: Tip[]) {
  const left = c.income + c.extra - c.fixedTotal
  if (!c.hasPlan || left <= 0) return
  const tenth = r100(left * 0.1)
  const rate = c.saveTotal / left
  if (rate >= 0.1) {
    out.push({
      id: 'save', kind: 'strength', saving: null, go: null,
      title: L('You pay yourself first', 'Unajilipa kwanza'),
      why: L(`${n.kes(c.saveTotal)}, ${Math.round(rate * 100)}% of what's left after bills, goes to savings before anything else.`,
        `${n.kes(c.saveTotal)}, ${Math.round(rate * 100)}% ya kilichobaki baada ya bili, inaenda akiba kabla ya kitu kingine.`),
      action: L('That habit is what builds a cushion. Keep it.', 'Tabia hiyo ndiyo inayojenga akiba ya dharura. Iendeleze.'),
    })
  } else {
    out.push({
      id: 'save', kind: 'tip', saving: null, go: 'budget',
      title: c.saveTotal > 0 ? L('Nudge your savings up', 'Ongeza akiba kidogo') : L('Pay yourself first', 'Jilipe kwanza'),
      why: c.saveTotal > 0
        ? L(`${n.kes(c.saveTotal)} goes to savings: ${Math.round(rate * 100)}% of what's left after bills.`, `${n.kes(c.saveTotal)} inaenda akiba: ${Math.round(rate * 100)}% ya kilichobaki baada ya bili.`)
        : L('Nothing is set aside for savings this month.', 'Hakuna kilichotengwa kwa akiba mwezi huu.'),
      action: L(`Set ${n.kes(tenth)} aside first, a tenth of what's left after bills. It comes off before Safe to spend, so it's never spent by accident.`,
        `Tenga ${n.kes(tenth)} kwanza, sehemu ya kumi ya kilichobaki baada ya bili. Inatolewa kabla ya Salama kutumia, kwa hiyo haitumiki kwa bahati mbaya.`),
    })
  }
}

/** Loans and contributions (Fuliza, M-Shwari, SACCO, chama) as a share of income. */
function loans(s: Snapshot, c: MonthView, n: Names, out: Tip[]) {
  const income = c.income + c.extra
  const total = live(s, 'budget_lines')
    .filter((l) => str(l, 'ym') === c.ym && str(l, 'type') === 'fixed' && str(l, 'kind') === 'loan')
    .reduce((a, l) => a + (num(l, 'amount') ?? 0), 0)
  if (income <= 0 || total / income < 0.2) return
  out.push({
    id: 'loans', kind: 'tip', saving: null, go: 'budget',
    title: L(`Loans take ${Math.round((total / income) * 100)}% of your income`, `Mikopo inachukua ${Math.round((total / income) * 100)}% ya mapato yako`),
    why: L(`${n.kes(total)} this month goes to loans and contributions.`, `${n.kes(total)} mwezi huu inaenda kwa mikopo na michango.`),
    action: L('Clear one before taking another, Fuliza included. Each one cleared is money back in your hands every month.',
      'Maliza mmoja kabla ya kuchukua mwingine, Fuliza pia. Kila mkopo unaomaliza ni pesa inayorudi mikononi mwako kila mwezi.'),
  })
}
