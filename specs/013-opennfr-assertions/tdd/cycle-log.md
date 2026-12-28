# TDD cycle log: OpenNFR v0.19.0

**Tasks**: BCKLG-1481

## Red

`sbt -batch "Test/testOnly org.galaxio.gatling.assertions.opennfr.*"` with the new tests and the old code:

```
Tests: succeeded 71, failed 16, canceled 0, ignored 0, pending 0
```

- build assertions equal to the deprecated path's ? the WHOLE set, nothing subtracted
- produce exactly eleven, with no duplicates
- contain the eleventh, the group-only scope
- refuse a predicate carrying no metric at all
- refuse the group metric anywhere else ? the reciprocal direction
- be refused, and the refusal must name the replacement to write instead
- render a hierarchy-only selector when paired with the group metric
- refuse the group metric under any other selector
- convert ns, us, min and h exactly, for a request and for a group
- refuse a threshold that is not a whole number of milliseconds rather than rounding it
- record the one spelling it still accepts against the published table
- refuse count and rate over a metric as the published table does, with no disagreement left to point at
- build the same assertion values from the same document
- render the same assertions for a group-only document, on both surfaces
- warn about the pre-0.19 group metric on both surfaces, naming what to write and when it stops loading
- stay silent about a document that uses the current names

## Green

`sbt -batch compile Test/testOnly`: 1070 tests, 0 failed.
