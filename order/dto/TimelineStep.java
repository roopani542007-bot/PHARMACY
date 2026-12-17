package com.pharmacy.order.dto;

import java.time.LocalDateTime;

/** One step of the order tracking timeline shown to the customer. */
public class TimelineStep {

    private final String label;
    private final boolean done;
    private final boolean current;
    private final LocalDateTime time;
    private final String note;

    public TimelineStep(String label, boolean done, boolean current, LocalDateTime time, String note) {
        this.label = label;
        this.done = done;
        this.current = current;
        this.time = time;
        this.note = note;
    }

    public String getLabel() { return label; }
    public boolean isDone() { return done; }
    public boolean isCurrent() { return current; }
    public LocalDateTime getTime() { return time; }
    public String getNote() { return note; }
}
