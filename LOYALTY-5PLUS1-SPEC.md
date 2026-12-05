# Toot Fresh loyalty — approved rules

- Each **delivered, eligible ordinary order** earns exactly one point, with no daily limit.
- Orders containing offers or discounts earn zero points and cannot redeem a reward.
- Five points unlock a free sixth order; after redemption a new five-point cycle begins.
- Count points only on server-confirmed delivery, idempotently by order ID.
- Tie customer history to verified phone identity before public launch (a client-supplied phone alone is not proof).
- Keep rewards separate from delivery fees and other promotions.

## Open business rule — blocks automatic free checkout
The owner has not yet specified whether the entire sixth basket is free or whether there is a maximum reward amount, and whether delivery remains chargeable. **Do not silently assume unlimited free merchandise.** Build reward tracking and eligibility first; enable automatic redemption only after this rule is confirmed and end-to-end tested.

## Required tests
1. Five distinct eligible delivered orders => 5 points.
2. Ten orders in one day => ten points across cycles, not one point per day.
3. An offer/discount order => zero points.
4. Repeated delivered status call => no duplicate points.
5. Sixth qualifying redemption => exactly one reward consumed and cycle reset.
6. Concurrent redemption requests => at most one succeeds.
7. Cancelled/rejected orders => zero points.
8. Order price and delivery are calculated on server, not accepted from client.
