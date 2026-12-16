// Runs inside the current web app (index.html) to record its answers as reference ("golden") data for the Kotlin core.
// Paste into the browser console of the app (or run with the Browser pane's JavaScript tool). It changes nothing on disk:
// it swaps S in memory, fixes "today", and returns JSON. Notes and names are left out: only ids, dates and amounts.
(() => {
  const realIso = iso, realS = S, realSave = save;
  let FIXED = null;
  iso = d => d ? realIso(d) : FIXED; // today() calls iso() with no argument
  save = () => {};

  const clean = st => ({
    startDay: st.startDay || 1,
    cats: st.cats.map(c => ({id: c.id, carry: !!c.carry})),
    months: Object.fromEntries(Object.entries(st.months || {}).map(([k, m]) => [k, {
      income: +m.income || 0,
      extra: (m.extra || []).map(x => ({amount: +x.amount || 0, date: x.date})),
      lines: m.lines.map(l => ({id: l.id, type: l.type, amount: +l.amount || 0, catId: l.catId || null, loan: l.kind === 'loan',
        paid: !!l.paid, paidAmt: l.paidAmt ?? null, due: l.due || null, goalId: l.goalId || null}))}])),
    tx: st.tx.map(t => ({id: t.id, date: t.date, amount: +t.amount || 0, catId: t.catId})),
    goals: (st.goals || []).map(g => ({id: g.id, target: +g.target || 0, start: +g.start || 0, by: g.by || null, moves: (g.moves || []).map(m => ({amount: +m.amount || 0}))}))
  });

  const goalKind = (g, s) => s.tone === 'green' && g.target && !s.left ? 'REACHED'
    : g.by && s.monthsLeft === 0 ? 'SHORT' : g.by && s.monthly >= s.need - 0.5 ? 'ON_TRACK' : g.by ? 'BEHIND' : s.eta ? 'ETA' : 'NOTHING';

  const run = (name, st, today) => {
    // Back to the app's own field names (a loan is kind: 'loan' there)
    const app = JSON.parse(JSON.stringify(st));
    for (const m of Object.values(app.months)) m.lines = m.lines.map(({loan, ...l}) => loan ? {...l, kind: 'loan'} : l);
    FIXED = today; S = app; carryMemo = null;
    const cur = curYM();
    const yms = [...new Set([...Object.keys(S.months), ymAdd(cur, -1), cur, ymAdd(cur, 1)])].sort();
    const months = yms.map(ym => {
      const c = calc(ym);
      return {ym, start: ymStart(ym), end: ymEnd(ym), days: daysIn(ym), hasPlan: !!c.m,
        income: c.income, extra: c.extra, fixedTotal: c.fixedTotal, paidFixed: c.paidFixed, unpaidFixed: c.unpaidFixed,
        loanTotal: c.loanTotal, unpaidLoans: c.unpaidLoans, billsTotal: c.billsTotal, unpaidBills: c.unpaidBills, unpaidCount: c.unpaidCount,
        saveTotal: c.saveTotal, limitTotal: c.limitTotal, spent: c.spent, unplanned: c.unplanned, spendable: c.spendable,
        unallocated: c.unallocated, daysLeft: c.daysLeft, spentToday: c.spentToday, dailyGuide: c.dailyGuide, safeToday: c.safeToday,
        byCat: c.byCat,
        cats: c.cats.map(x => ({lineId: x.line.id, catId: x.line.catId, spent: x.spent, limit: x.limit, planned: x.planned, carried: x.carried, left: x.left, pct: x.pct, tone: status(x)[0]})),
        guides: guidesFor(ym, c),
        due: c.fixed.map(l => ({lineId: l.id, date: dueDate(l, ym) || null}))};
    });
    const f = forecast(cur);
    const goals = S.goals.map(g => { const s = goalStats(g); return {id: g.id, saved: s.saved, left: s.left, pct: s.pct, monthly: s.monthly, monthsLeft: s.monthsLeft, need: s.need, eta: s.eta, tone: s.tone, kind: goalKind(g, s)}; });
    return {name, today, cur, state: st, months,
      forecast: !f ? null : f.early ? {early: true, payday: f.payday, need: f.need}
        : {early: false, pace: f.pace, payday: f.payday, lastDay: f.lastDay, end: f.end, guide: f.guide, ok: f.ok, over: f.over, runOut: f.runOut || null, short: f.short ?? null},
      goals};
  };

  // Calendar maths for every month-start setting the app allows to be picked in practice
  const calendar = () => {
    const out = [];
    for (const sd of [1, 2, 12, 15, 16, 25, 28]) {
      S = {...S, startDay: sd};
      const yms = ['2026-01', '2026-02', '2026-03', '2026-12', '2027-01', '2028-02', '2028-03'];
      const dates = ['2026-01-01', '2026-01-15', '2026-01-16', '2026-01-31', '2026-02-28', '2026-03-01', '2026-12-24', '2026-12-25', '2026-12-31',
        '2027-01-01', '2028-02-28', '2028-02-29', '2028-03-01', '2028-12-31'];
      out.push({startDay: sd, months: yms.map(ym => ({ym, start: ymStart(ym), end: ymEnd(ym), days: daysIn(ym), next: ymAdd(ym, 1), prev: ymAdd(ym, -1), plus13: ymAdd(ym, 13), minus25: ymAdd(ym, -25)})),
        dates: dates.map(ds => ({date: ds, ym: ymOf(ds), dayNo: dayNo(ymOf(ds), ds)}))});
    }
    return out;
  };

  // A three-month synthetic budget that exercises every rule: carry-over, bills paid over/under/in part, loans with
  // due days (including the 31st in February), extra income, unplanned spending, spending today and a future date, goals.
  const synth = startDay => {
    let seed = 7; const rnd = () => (seed = (seed * 1103515245 + 12345) % 2147483648) / 2147483648;
    const cats = ['food', 'transport', 'airtime', 'fun', 'health'];
    const tx = []; let n = 0;
    for (let day = 0; day < 85; day++) {
      const ds = realIso(new Date(2026, 11, 1 + day));
      const k = Math.floor(rnd() * 3);
      for (let i = 0; i < k; i++) tx.push({id: 't' + (n++), date: ds, amount: 50 * (1 + Math.floor(rnd() * 30)), catId: cats[Math.floor(rnd() * cats.length)]});
    }
    tx.push({id: 'tFuture', date: '2027-02-25', amount: 700, catId: 'food'});
    const L = (id, type, amount, o = {}) => ({id, type, amount, catId: null, loan: false, paid: false, paidAmt: null, due: null, goalId: null, ...o});
    return {startDay, cats: [{id: 'food', carry: true}, {id: 'transport', carry: true}, {id: 'airtime', carry: false}, {id: 'fun', carry: false}, {id: 'health', carry: false}],
      months: {
        '2026-12': {income: 40000, extra: [{amount: 5000, date: '2026-12-10'}], lines: [
          L('rent', 'fixed', 12000, {paid: true, due: 1}), L('water', 'fixed', 1500, {paid: true, paidAmt: 1800}), L('power', 'fixed', 2000, {paid: true, paidAmt: 1500}),
          L('fuliza', 'fixed', 3000, {loan: true, paidAmt: 1000, due: 31}), L('sav1', 'save', 4000, {goalId: 'g1'}),
          L('lf', 'spend', 8000, {catId: 'food'}), L('lt', 'spend', 3000, {catId: 'transport'}), L('la', 'spend', 1000, {catId: 'airtime'})]},
        '2027-01': {income: 40000, extra: [], lines: [
          L('rent', 'fixed', 12000, {paid: true, due: 1}), L('sacco', 'fixed', 2500, {loan: true, paid: true, due: 15}), L('chama', 'fixed', 1000, {loan: true, due: 30}),
          L('sav1', 'save', 4000, {goalId: 'g1'}), L('sav2', 'save', 1000),
          L('lf', 'spend', 8000, {catId: 'food'}), L('lt', 'spend', 3000, {catId: 'transport'}), L('la', 'spend', 1200, {catId: 'airtime'})]},
        '2027-02': {income: 42000, extra: [{amount: 1500, date: '2027-02-03'}], lines: [
          L('rent', 'fixed', 12000, {due: 5}), L('sacco', 'fixed', 2500, {loan: true, due: 31}), L('sav1', 'save', 5000, {goalId: 'g1'}),
          L('lf', 'spend', 9000, {catId: 'food'}), L('lt', 'spend', 2500, {catId: 'transport'}), L('lx', 'spend', 1500, {catId: 'fun'})]}},
      tx,
      goals: [{id: 'g1', target: 60000, start: 2000, by: '2027-08', moves: [{amount: 1500}, {amount: -500}]},
        {id: 'g2', target: 10000, start: 0, by: null, moves: []},
        {id: 'g3', target: 5000, start: 6000, by: null, moves: []},
        {id: 'g4', target: 30000, start: 0, by: '2027-02', moves: []}]};
  };

  // The app's own December test data (Settings → Load test data), built in memory as of 13 Dec 2026: nothing is saved
  const makeSample = () => {
    const keep = {resetView, animateView, toast};
    FIXED = '2026-12-13'; resetView = animateView = toast = () => {};
    try { fillSample(); return clean(S); } finally { ({resetView, animateView, toast} = keep); }
  };

  try {
    const sample = makeSample();
    const scenarios = [
      run('sample', sample, '2026-12-13'),
      run('sample_payday25', {...sample, startDay: 25}, '2026-12-13'),
      run('sample_payday12_early', {...sample, startDay: 12}, '2026-12-13'),
      run('synth', synth(1), '2027-02-20'),
      run('synth_payday16', synth(16), '2027-02-20'),
      run('synth_payday28', synth(28), '2027-02-20'),
      run('synth_first_of_month', synth(1), '2027-02-01'),
      run('synth_after_plan', synth(1), '2027-03-02'),
      run('synth_overspent', (() => { const s = synth(1); s.tx.push({id: 'big', date: '2027-02-20', amount: 50000, catId: 'fun'}); return s; })(), '2027-02-20'),
      run('empty', {startDay: 1, cats: [{id: 'food', carry: false}], months: {}, tx: [], goals: []}, '2026-12-16')
    ];
    return JSON.stringify({generatedFrom: 'mysalio/index.html', scenarios, calendar: calendar()});
  } finally {
    iso = realIso; S = realS; save = realSave; carryMemo = null;
  }
})()
