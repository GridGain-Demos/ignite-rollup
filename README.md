# Ignite Rollup

## Overview

A very common pattern that we see with many clients, is that data is
fed into an Apache Ignite or GridGain cluster into two tables: one is
the full data, the second is a summary, or rollup, of that data.

With GridGain’s SQL engine, it’s not always necessary to have a summary
table at all! For many, perhaps most, use cases, the fact that the data
is held in memory and distributed efficiently means that even a complex
“group by” expression can be performed very quickly.

However, when the lowest latency is required, performing those aggregations
dynamically is not going to cut it. Here we typically “pre-aggregate” the
data, creating a summary table (or a materialized view) that can be queried
directly.

This is a demo project showing a couple of ways you might implement
that.

## How to run

It's designed to run on your local machine, in an IDE. It'll need
some minor changes to run on "real" servers.

1. Create a GridGain cluster. I used Docker Compose to create a small cluster
2. Run `EventRollupServiceClient` to see the event driven version. It will create the tables if they don't already exist
3. Connect using a JDBC client and insert some records
```
sql-cli> insert into base values (1,1,1), (2,2,1), (3,2,2);
Updated 3 rows.

sql-cli> select * from rollup_table;
╔════╤════════════╤══════╗
║ ID │ FOREIGNKEY │ DATA ║
╠════╪════════════╪══════╣
║ 1  │ 1          │ 1    ║
╟────┼────────────┼──────╢
║ 2  │ 1          │ 3    ║
╚════╧════════════╧══════╝
```
4. See what happens
5. Try with the TimedRollupServiceClient

## Description

* *EventRollupServiceClient*. Listens to the base table using a Continuous Query. Updates the
summary table immediately
* *TimedRollupServiceClient*. Periodically executed a SQL query to generate the summary
* *EventRollupServiceScalableClient*. More scalable version of the event-driven approach. Rather than have a single listener for the whole cluster in a client, creates a listener for each partition
* *TimedRollupServiceScalableClient*. More scalable version of the timed approach. Rather than have a single SQL query for the whole table/cluster, it runs the same job per-partition

See the blog for a more detailed description.

## Notes

While most of this is applicable to Apache Ignite, you'll need GridGain Community Edition or better to run the event-driven sample code. The code was last tested on GridGain 9.1.17.