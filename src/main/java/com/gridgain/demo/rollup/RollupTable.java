package com.gridgain.demo.rollup;

import org.apache.ignite.catalog.annotations.Column;
import org.apache.ignite.catalog.annotations.Id;

public record RollupTable (
    @Id
    @Column("id")
    Long id,
    @Id
    @Column("foreignKey")
    Long foreignKey,
    @Column("data")
    Long data) {}
