package com.babycare.app.domain;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Single serial transition model for the saved rules. AlarmManager, boot and user actions all
 * reconcile through this engine rather than scheduling on their own.
 */
public final class ReminderEngine {
    public enum Action { REFRESH, FIRE, SNOOZE, OFF }

    private final Map<ReminderRule.Kind, ReminderRule> rules = new HashMap<>();
    /** One issued delivery per kind. Surviving until acknowledged, replaced on a new anchor. */
    private final Map<ReminderRule.Kind, ReminderPlanner.Occurrence> fired = new HashMap<>();
    private boolean available = true;
    private String problem = "";

    public void put(ReminderRule rule) {
        if (rule == null || !rule.valid()) throw new IllegalArgumentException("Invalid reminder");
        rules.put(rule.kind, rule.copy());
        if (!rule.enabled || rule.mode != ReminderRule.Mode.INTERVAL) fired.remove(rule.kind);
    }

    public ReminderRule get(ReminderRule.Kind kind) {
        ReminderRule r = rules.get(kind);
        return r == null ? ReminderRule.initial(kind) : r.copy();
    }

    public List<ReminderRule> all() {
        List<ReminderRule> list = new ArrayList<>();
        for (ReminderRule.Kind k : ReminderRule.Kind.values()) {
            if (rules.containsKey(k)) list.add(rules.get(k).copy());
        }
        return list;
    }

    public ReminderPlanner.Occurrence issuedOf(ReminderRule.Kind kind) {
        ReminderPlanner.Occurrence f = fired.get(kind);
        return f == null ? null : f.copy();
    }

    public void setAvailable(boolean available, String problem) {
        this.available = available;
        this.problem = problem == null ? "" : problem;
    }

    public boolean isAvailable() { return available; }
    public String getProblem() { return problem; }

    public void retainIssued(ReminderRule.Kind kind, ReminderPlanner.Occurrence o) {
        if (o != null) fired.put(kind, o.copy());
    }

    public ReminderPlanner.Occurrence preview(ReminderRule.Kind kind, RecentState facts, long now) {
        ReminderRule r = rules.get(kind);
        if (r == null || !r.enabled) return null;
        ReminderPlanner.Occurrence old = fired.get(kind);
        if (r.mode == ReminderRule.Mode.CLOCK) {
            if (old != null && old.snooze && old.at >= now) return old.copy();
            if (old != null && old.at == -1) {
                ReminderPlanner.Occurrence next = ReminderPlanner.plan(r, facts, now);
                long nextDue = old.dueAt + (r.kind == ReminderRule.Kind.WAKE ? 0 : 24 * 60 * TimeUtils.MINUTE_MS);
                return next != null && next.dueAt >= round(nextDue) ? next : null;
            }
            return ReminderPlanner.plan(r, facts, now);
        }
        if (old != null) return visible(r, old);
        return ReminderPlanner.plan(r, facts, now);
    }

    private static boolean quietAt(ReminderRule r, long t) { return ReminderPlanner.quietAt(r, t); }
    private static long quietUntil(ReminderRule r, long t) { return ReminderPlanner.quietUntil(r, t); }

    private static ReminderPlanner.Occurrence visible(ReminderRule r, ReminderPlanner.Occurrence o) {
        ReminderPlanner.Occurrence shown = o.copy();
        if (o.at == -1) {
            shown.at = r.mode == ReminderRule.Mode.INTERVAL ? o.dueAt + 24 * 60 * TimeUtils.MINUTE_MS
                    : o.dueAt + (r.kind == ReminderRule.Kind.WAKE ? 0 : 24 * 60 * TimeUtils.MINUTE_MS);
        }
        if (r.mode == ReminderRule.Mode.INTERVAL) {
            shown.at = ReminderPlanner.quietAt(r, shown.at) ? ReminderPlanner.quietUntil(r, shown.at) : round(shown.at);
        }
        return shown;
    }

    /** A delivered one-off is not cancelled by a newly entered past record. */
    private static boolean alreadyConsumed(ReminderEngine engine, ReminderRule r) {
        ReminderPlanner.Occurrence old = engine.fired.get(r.kind);
        return old != null && (old.at == -1 || (old.snooze));
    }

    public ReminderPlanner.Occurrence reconcile(ReminderRule.Kind kind, Action action,
                                                 RecentState facts, long now) {
        ReminderRule r = rules.get(kind);
        if (r == null || !r.enabled) return null;
        ReminderPlanner.Occurrence prior = fired.remove(kind);
        ReminderPlanner.Occurrence fresh = !alreadyConsumed(this, r) ? ReminderPlanner.plan(r, facts, now) : null;
        if (fresh != null) {
            fresh.kind = kind;
        } else if (r.mode == ReminderRule.Mode.INTERVAL && kind == ReminderRule.Kind.FEEDING
                && (facts == null || facts.lastFeeding == null || facts.lastFeeding.occurredAt > now)) {
            facts = new RecentState();
        } else if (prior != null && action == Action.FIRE) {
            fired.put(kind, prior);
            return reconcileCurrent(kind, action, now);
        }
        if (fresh != null) fresh.kind = kind;
        if (r.mode == ReminderRule.Mode.INTERVAL) {
            boolean sameAnchor = prior != null && fresh != null
                    && prior.anchorAt == fresh.anchorAt && (kind != ReminderRule.Kind.FEEDING || prior.anchorId == fresh.anchorId);
            if (action == Action.FIRE && prior != null && (fresh == null || !sameAnchor)) {
                return reconcileCurrent(kind, action, now); // a newly true record supersedes the queued gesture
            }
            if (prior != null && sameAnchor) {
                if (prior.quiet && prior.at == prior.dueAt && quietAt(r, prior.at)) {
                    prior.at = ReminderPlanner.quietUntil(r, prior.at);
                }
                if (prior.at >= fresh.at || action == Action.SNOOZE) {
                    fired.put(kind, prior);
                    return reconcileCurrent(kind, action, now);
                }
            } else if (prior != null && action == Action.SNOOZE) {
                return null; // old gesture does not belong to a current anchor, so cannot be postponed.
            }
            if (fresh == null) return null;
            if (action == Action.FIRE && fresh.at <= now) {
                ReminderPlanner.Occurrence sentFresh = fresh.copy();
                ReminderPlanner.Occurrence consumed = visible(r, fresh);
                consumed.at = -1;
                fired.put(kind, consumed);
                return sentFresh;
            }
            if (fresh.at >= now - TimeUtils.MINUTE_MS) fired.put(kind, visible(r, fresh));
            return null;
        }
        if (prior != null && prior.snooze && prior.at >= now && !quietAt(r, prior.at)) {
            fired.put(kind, prior);
            return null;
        }
        if (action == Action.SNOOZE) {
            return prior == null ? null : rescheduleSnooze(kind, r, prior, now);
        }
        if (action == Action.FIRE && prior != null && prior.at <= now && (fresh == null || fresh.snooze && prior.at > fresh.at)) {
            return prior.copy();
        }
        if (action == Action.FIRE && (prior == null || prior.at != -1) && fresh != null && fresh.at <= now) {
            ReminderPlanner.Occurrence consumed = visible(r, fresh);
            consumed.at = -1;
            fired.put(kind, consumed);
            return fresh.copy();
        }
        if (prior != null && prior.at == -1) {
            ReminderRule.Kind ref = kind;
            Map<ReminderRule.Kind, ReminderPlanner.Occurrence> keep = new HashMap<>();
            keep.put(ref, prior);
            fired.clear();
            fired.putAll(keep);
            // a clock reminder missed before the new record should not explode into an old catch-up
            if (fresh != null && fresh.at <= now) return null;
        }
        return null;
    }

    private ReminderPlanner.Occurrence reconcileCurrent(ReminderRule.Kind kind, Action action, long now) {
        ReminderRule r = rules.get(kind);
        ReminderPlanner.Occurrence prior = fired.get(kind);
        if (prior.at <= now && !quietAt(r, prior.at) && prior.at >= quietUntil(r, now - TimeUtils.MINUTE_MS)) {
            if (action == Action.SNOOZE) return rescheduleSnooze(kind, r, prior, now);
            if (action == Action.FIRE) {
                ReminderPlanner.Occurrence result = prior.copy();
                ReminderPlanner.Occurrence sent = visible(r, prior);
                sent.prevAt = sent.at; sent.at = -1; sent.deliveredAt = now;
                fired.put(kind, sent);
                return result;
            }
        }
        if (action != Action.SNOOZE || prior.at >= now) fired.put(kind, prior);
        return null;
    }

    private ReminderPlanner.Occurrence rescheduleSnooze(ReminderRule.Kind kind, ReminderRule r,
                                                        ReminderPlanner.Occurrence prior, long now) {
        long at = TimeUtils.minuteFloor(prior.at) + ReminderPlanner.DELAY_MS;
        if (!ReminderPlanner.allowedFor(at, r, now)) {
            return null;
        }
        prior.snooze = true;
        prior.at = at;
        fired.put(kind, prior);
        return null;
    }

    public Map<ReminderRule.Kind, ReminderPlanner.Occurrence> firedView() {
        Map<ReminderRule.Kind, ReminderPlanner.Occurrence> copy = new HashMap<>();
        for (Map.Entry<ReminderRule.Kind, ReminderPlanner.Occurrence> e : fired.entrySet()) {
            copy.put(e.getKey(), e.getValue().copy());
        }
        return copy;
    }
    public static long round(long t) { return Math.floorDiv(t + TimeUtils.MINUTE_MS / 2, TimeUtils.MINUTE_MS) * TimeUtils.MINUTE_MS; }

    public long firedAt(ReminderRule.Kind kind) {
        ReminderPlanner.Occurrence o = this.fired.get(kind);
        return o == null ? 0 : o.deliveredAt;
    }

    public void unsend(ReminderRule.Kind kind) {
        ReminderPlanner.Occurrence o = this.fired.get(kind);
        if (o == null || o.at != -1) return;
        if (o.prevAt == -1) { this.fired.remove(kind); return; }
        o.at = o.prevAt;
        o.prevAt = -1;
        o.deliveredAt = 0;
    }

}
