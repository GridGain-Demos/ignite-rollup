package com.gridgain.demo.rollup;

import org.apache.ignite.catalog.annotations.Column;
import org.apache.ignite.catalog.annotations.ColumnRef;
import org.apache.ignite.catalog.annotations.Id;
import org.apache.ignite.catalog.annotations.Table;

@Table(colocateBy = @ColumnRef("foreignKey"))
public record RollupTable(
    @Id
    @Column("id")
    Long id,
    @Id
    @Column("foreignKey")
    Long foreignKey,
    @Column("data")
    Long data) {}
