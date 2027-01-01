# How to store a month's points

Status: **decided: stints** (January 2027). Part of the [rewrite specification](./spec.md).

Folding@Home only reports one growing total for a username and passkey. The system has to work out which part of it was earned this month, with which
multiplier and for which team. This compares how that is stored today with a proposed replacement.

## What happens today

Five tables hold the points of the running month:

| Table | Contents | Rows |
| ----- | -------- | ---- |
| `user_total_stats` | What Folding@Home reported | One for each user and update. Only the latest is used |
| `user_initial_stats` | The total that counting starts from | Only the latest of each user is used |
| `user_offset_tc_stats` | Points that no longer change, and manual adjustments, added together | One for each user |
| `user_tc_stats_hourly` | The score after each update | One for each user and update |
| `retired_user_stats` | The final score of a user who left a team | One each time a user leaves |

The score is `(total - initial) * multiplier + offset`, and what happens to these tables depends on the event:

| Event | Total | Initial | Offset | Hourly score | Retired |
| ----- | ----- | ------- | ------ | ------------ | ------- |
| Hourly update | New row | Set, if there is none | | New row | |
| Hardware, multiplier, username or passkey change | | Set to the total now | Replaced with the score so far | | |
| Manual adjustment | New row | | Increased or decreased | New row | |
| Team change | | Set to the last stored total | Deleted | New row with 0 | New row |
| User deleted | Deleted | Deleted | Deleted | Deleted | New row |
| Month reset | | Deleted | Deleted | New row with 0 | Deleted |

This works, and its known bugs were fixed in January 2027. What remains comes from the design:

1. **The reason for a score is lost.** The offset is one number that mixes earlier hardware and manual adjustments. Nobody can later see which
   multiplier applied to which points, or that an admin changed something.
2. **Every event must change several tables correctly.** No transaction covers them, so a failure in between leaves a wrong score. For example, a
   deleted user is removed before their retired stats are stored: if the second step fails, the team loses the points.
3. **Each new kind of event needs its own combination** of the steps in the table above.
4. **Mistakes are hard to repair.** The raw totals are kept, but the multipliers and starting totals that applied to them have been overwritten.

Only the second problem can be fixed by adding transactions alone.

## The proposal: stints

A stint is a period in which a user's team, multiplier, username and passkey all stayed the same. When one of them changes, the stint ends and another
starts. Two tables replace the initial, offset, retired and total stats:

- `stints`: user, team, hardware, multiplier, total at the start, latest total, points, and start and end time
- `adjustments`: user, team, points, units, reason, admin and time

The hourly scores stay, for the history pages. Each also gets the stint it belongs to, and the raw total points and units that Folding@Home
reported. See [Raw values](#raw-values-from-foldinghome).

| Event | What happens |
| ----- | ------------ |
| Hourly update | The latest total and points of the current stint are updated, and an hourly row is added with the raw total and the score |
| Hardware, multiplier, username or passkey change | The stint ends, and another starts |
| Team change | The stint ends, and another starts for the new team |
| User deleted | The stint ends |
| Manual adjustment | A row in `adjustments` |
| New month | Stints belong to a month, so new ones start and nothing is deleted |

A user's score is the sum of their stints and adjustments for their current team. A team's score is the sum of all of its stints and adjustments. A
"retired user" needs no table: it is a user with ended stints on a team that they are no longer on.

## The same month, both ways

1. Alice is on team A, with hardware that has a multiplier of 1.50. Her total is 10,000,000.
2. She earns 1,000 points, and then changes to hardware with a multiplier of 2.00.
3. She earns 500 points. An admin takes off 200 multiplied points.
4. She moves to team B, and earns 300 points.

Both designs give team A 2,300 points (1,500 + 1,000 - 200), and team B 600.

**Today**, this is all that is left to explain it, apart from the hourly scores:

| Table | Row |
| ----- | --- |
| Initial | Alice: 10,001,500 |
| Offset | None |
| Retired | Alice, team A: 2,300 |

**With stints**:

| Stint | Team | Multiplier | From | To | Multiplied points |
| ----- | ---- | ---------- | ---- | -- | ----------------- |
| 1 | A | 1.50 | 10,000,000 | 10,001,000 | 1,500 |
| 2 | A | 2.00 | 10,001,000 | 10,001,500 | 1,000 |
| 3 | B | 2.00 | 10,001,500 | 10,001,800 | 600 |

| Adjustment | Team | Multiplied points | Reason | Admin |
| ---------- | ---- | ----------------- | ------ | ----- |
| 1 | A | -200 | Passkey used on two GPUs | Bob |

## Comparison

| | Current tables | Stints |
| - | -------------- | ------ |
| Explaining a score | Only from logs, if they still exist | Every part is a row, and the UI can show it |
| Correcting a mistake | By working out a manual adjustment | The wrong row can be found, corrected and recalculated |
| Handling an event | A different combination of tables each time | End one row and start another |
| Team history | Needs the team to be added elsewhere | The team is part of every row |
| Earlier months | The raw totals, hourly scores and monthly result remain, but not what connects them | The details of every month stay |
| Raw values from Folding@Home | Every one is kept | Every one is kept |
| Proven | **Yes**: used in real competitions, with tests | **No**: new code for the most important calculation |
| Work | **Less**: keep the logic, and add transactions | More: new logic, and the tests have to be adapted |
| Reading a score | **One row** | The sum of a few rows |
| Database size | Two rows for each user and update | **Smaller**: one row for each user and update, plus a few stints a month |

A multiplier update in the middle of a month starts a new stint for every user of that hardware. That is correct, but makes their list longer.

The import of the old competition is the same either way: it only needs the monthly results and hourly scores.

## Database size

A stint is a period, not an update. It is one row that is updated every hour, and a user usually has one to three in a month. So the size is decided by
the rows that are added at each update. For 100 users, with about 700 updates in a month:

| | Current tables | Stints |
| - | -------------- | ------ |
| Raw totals | 70,000 rows | In the hourly rows |
| Hourly scores | 70,000 rows | 70,000 rows, each slightly larger |
| Initial, offset and retired stats | Up to a few hundred rows | None |
| Stints and adjustments | None | Usually 100 to 300 rows |
| **Total for a month** | **About 140,000 rows** | **About 70,000 rows** |

Either is small for PostgreSQL: a row is well under 200 bytes, including its indexes.

## Raw values from Folding@Home

Every value that Folding@Home reports is kept, in the same hourly row as the score that was calculated from it:

| Time | Stint | Raw total points | Raw total units | Points | Multiplied points | Units |
| ---- | ----- | ---------------- | --------------- | ------ | ----------------- | ----- |
| 10:55 | 1 | 10,000,400 | 5,004 | 400 | 600 | 4 |
| 11:55 | 1 | 10,001,000 | 5,010 | 1,000 | 1,500 | 10 |

The stint has the starting total and multiplier, so every score can be calculated again from the raw values. Today that isn't possible after a
change, as the starting total and multiplier are overwritten.

If Folding@Home is read at another time, such as when a stint ends, that value is stored as a row too. A failed request stores nothing.

## A smaller alternative

Keep the current tables, run each event in one transaction, and add a log of every event with its multiplier, points and admin. This solves the second
problem and most of the first with less risk. But the log is only for reading: scores aren't calculated from it, so the two can disagree.

## Recommendation

**Stints**, because the backend is being rewritten anyway: the database access, transactions and schedule around this logic all change. No competition
is running, so there are no live scores to convert. Without a rewrite, the smaller alternative would be the better choice.

The risk is new code for the calculation that matters most. To limit it, the scenarios of the current `TeamCompetitionStatsTest` must give the same
scores with stints, except where the specification changes a rule on purpose.
