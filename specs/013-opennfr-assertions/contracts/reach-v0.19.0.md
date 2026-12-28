# Contract: OpenNFR reach at upstream `v0.19.0`

**Tasks**: BCKLG-1481

**Source**: upstream `docs/reference/gatling.md` at release `v0.19.0`. That page is the tables' only home. This file restates
only the rows that differ from what `specs/014-perf-templates-cookies/contracts/reach-v0.8.0.md` transcribes.

| Row | `v0.8.0` | `v0.19.0` | This library |
|---|---|---|---|
| `loadtest.group.cumulated_duration` under a group-only selector | not a name | **can** | renders the group's cumulated response time |
| `loadtest.group.duration` | **can**, the cumulated time | **cannot**: it is the wall-clock time of a traversal | renders as before with a warning until 2.0.0 (FR-101) |
| units of response time | `ms`, `s` | `ns`, `us`, `ms`, `s`, `min`, `h` | follows upstream |
| `allRequests.count`, `failedRequests.count` target | `Int` | `Long` | already `Long` |

## Requirements

- **FR-101**: A document written for picatinny 1.31.0 with `loadtest.group.duration` under a group-only selector MUST render
  the same assertion as before, and MUST log one warning per predicate naming the predicate,
  `loadtest.group.cumulated_duration` and `2.0.0`, from both the Scala and the Java surface.
- **FR-102**: A document that uses only current names MUST log nothing.
- **FR-103**: `ns`, `us`, `min` and `h` MUST convert exactly, and a threshold that is not a whole number of milliseconds
  MUST be refused.

## Test Model

| Requirement | Real case | Layer | Assertion |
|---|---|---|---|
| FR-101 | the legacy group document, loaded by each surface | facade delegation | one warning with the three names, equal on both |
| FR-102 | the translated `nfr.yaml` | unit | no warning |
| FR-103 | `500000 us`, `0.5 h`, `1500 ns` | unit | the exact assertion, or a refusal naming a whole number |
