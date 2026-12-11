package io.fluxmenu.core;

import java.util.ArrayList;
import java.util.List;

public final class DrawList {
    private final List<Command> commands = new ArrayList<>();
    private final List<HitRegion> hits = new ArrayList<>();

    public void add(Command c) { commands.add(c); }
    public void addHit(HitRegion r) { hits.add(r); }

    public List<Command> commands() { return commands; }
    public List<HitRegion> hits() { return hits; }

    public void clear() { commands.clear(); hits.clear(); }
}