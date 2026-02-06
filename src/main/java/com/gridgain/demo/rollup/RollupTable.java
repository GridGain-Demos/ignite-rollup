package com.gridgain.demo.rollup;

import org.apache.ignite.catalog.annotations.ColumnRef;
import org.apache.ignite.catalog.annotations.Id;
import org.apache.ignite.catalog.annotations.Table;

@Table(colocateBy = @ColumnRef("foreignKey"))
public record RollupTable(
    @Id
    long id,
    @Id
    long foreignKey,
    long value) {}
