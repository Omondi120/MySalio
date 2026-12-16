"""Writes the web app's December test data ("Isaya") as an Android app data file, for the emulator only.

Usage: python -I tools/make_test_data.py OUT.json [YYYY-MM-DD today]
Same budget as the web app's Settings > Load test data: spending up to today, never future-dated.
"""
import json, sys, uuid

out = sys.argv[1]
today = sys.argv[2] if len(sys.argv) > 2 else '2026-12-16'
ym = '2026-12'
T = 1_797_000_000_000  # an old change time, so anything real wins

cats = [('food', 'Food', '\U0001F372', '#c2410c'), ('transport', 'Transport', '\U0001F68C', '#1f5fa8'),
        ('airtime', 'Airtime & data', '\U0001F4F1', '#6d3fc0'), ('household', 'Household', '\U0001F9FA', '#0e7468'),
        ('personal', 'Personal', '\U0001F9F4', '#a8285f'), ('entertainment', 'Entertainment', '\U0001F3AC', '#a16207'),
        ('family', 'Family support', '\U0001F46A', '#3f7a1e'), ('health', 'Health', '\U0001F48A', '#b42318'),
        ('other', 'Other', '\U0001F4E6', '#56655d')]

data = {c: [] for c in ['categories', 'months', 'extra_incomes', 'budget_lines', 'transactions', 'goals', 'goal_moves', 'settings']}


def rec(col, id, **fields):
    data[col].append({'id': id, 'updated_at': T, **fields, 'dirty': True})


for i, (cid, name, icon, color) in enumerate(cats):
    rec('categories', cid, name=name, icon=icon, color=color, position=i)
rec('months', ym, ym=ym, income=30000)
lines = [('fixed', 'Rent', 9000, True, None), ('fixed', 'Electricity & water', 1500, False, None),
         ('spend', None, 7000, False, 'food'), ('spend', None, 3500, False, 'transport'), ('spend', None, 1000, False, 'airtime'),
         ('spend', None, 1500, False, 'household'), ('spend', None, 800, False, 'personal'), ('save', 'Emergency fund', 3000, False, None)]
for i, (type, name, amount, paid, cat) in enumerate(lines):
    rec('budget_lines', f'l{i}', ym=ym, type=type, name=name, amount=amount, paid=paid, cat_id=cat,
        goal_id='g-emerg' if type == 'save' else None, position=i)
rec('goals', 'g-emerg', name='Emergency fund', target=50000, start=15000, by_ym='2027-12')
rec('goal_moves', 'gm1', goal_id='g-emerg', date='2026-12-05', amount=2000, note='Chama payout')
rows = [(1, 'transport', 500, 'M-Pesa', 'Matatu fare, week 1'), (1, 'airtime', 500, 'M-Pesa', 'Monthly data bundle'),
        (2, 'food', 1000, 'Bank', 'Supermarket'), (3, 'household', 450, 'M-Pesa', 'Soap & tissue'),
        (4, 'food', 150, 'Cash', 'Lunch'), (5, 'food', 200, 'Cash', 'Mama mboga'), (5, 'airtime', 300, 'M-Pesa', 'Data top-up'),
        (6, 'transport', 100, 'Cash', 'Boda'), (6, 'entertainment', 600, 'M-Pesa', 'Movie night'), (7, 'health', 650, 'M-Pesa', 'Pharmacy'),
        (8, 'transport', 500, 'M-Pesa', 'Matatu fare, week 2'), (9, 'food', 900, 'Bank', 'Supermarket'),
        (10, 'personal', 300, 'Cash', 'Haircut'), (10, 'family', 1000, 'M-Pesa', 'Sent to mum'),
        (11, 'food', 150, 'Cash', 'Lunch'), (11, 'airtime', 350, 'M-Pesa', 'Data bundle'), (12, 'food', 250, 'Cash', 'Mama mboga'),
        (13, 'transport', 150, 'Cash', 'Boda'), (15, 'transport', 500, 'M-Pesa', 'Matatu fare, week 3'),
        (15, 'airtime', 300, 'M-Pesa', 'Data top-up'), (16, 'food', 1100, 'Bank', 'Supermarket')]
for i, (d, cat, amount, method, note) in enumerate(rows):
    date = f'{ym}-{d:02d}'
    if date <= today:
        rec('transactions', f't{i}', date=date, amount=amount, cat_id=cat, method=method, note=note)
rec('settings', 'name', value='Isaya')
rec('settings', 'last_method', value='M-Pesa')

json.dump({'v': 1, 'meta': {'token': None, 'phone': None, 'cursor': 0, 'last_sync_at': None}, 'data': data},
          open(out, 'w', encoding='utf-8'), ensure_ascii=False)
print('wrote', out, len(data['transactions']), 'purchases up to', today)
