package de.miraculixx.veinminer.config;

import java.util.Set;

/**
 * A named group of block IDs that veinmine together (e.g. oak_log + oak_leaves).
 */
public class BlockGroup {
    private String name;
    private Set<String> blocks;

    public BlockGroup() {
    }

    public BlockGroup(String name, Set<String> blocks) {
        this.name = name;
        this.blocks = blocks;
    }

    public String name() {
        return name;
    }

    public void name(String name) {
        this.name = name;
    }

    public Set<String> blocks() {
        return blocks;
    }

    public void blocks(Set<String> blocks) {
        this.blocks = blocks;
    }
}
