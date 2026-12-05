# Toot Fresh loyalty — approved rules

- Each **delivered, eligible ordinary order** earns exactly one point, with no daily limit.
- Orders containing offers or discounts earn zero points and cannot redeem a reward.
- Five points unlock a reward on the sixth eligible order, **up to JOD 2.00 off the merchandise subtotal**. If merchandise exceeds JOD 2.00, the customer pays the difference.
- Reward cannot be stacked with offers or discounts.
- Count points only on server-confirmed delivery, idempotently by order ID.
- Tie customer history to verified phone identity before public launch.
- The redemption must be atomic: reserve/consume a reward only once; no duplicate redemption on retries or concurrent requests.
- On successful reward redemption, start a new five-point cycle.
- Calculate all prices and discounts server-side in integer fils, not floating-point money.

## Pending clarification
Whether delivery fees are waived by the reward has **not** been specified. Until clarified, do not discount delivery fees automatically. The JOD 2.00 cap applies to merchandise only.

## Required tests
1. Five distinct eligible delivered orders => five points and one reward.
2. Ten orders in one day => each eligible delivered order counts, with cycles tracked correctly.
3. Any offer/discount order => zero points and no redemption.
4. Repeated delivered status => no duplicate point.
5. Sixth eligible order merchandise JOD 1.50 => discount JOD 1.50.
6. Sixth eligible order merchandise JOD 2.00 => discount JOD 2.00.
7. Sixth eligible order merchandise JOD 3.00 => discount JOD 2.00, customer pays JOD 1.00 plus any delivery fee.
8. Two concurrent redemption requests => at most one consumes the reward.
9. Cancelled/rejected orders => no point and no consumed reward.
10. Client-supplied prices ignored; server calculates totals.
