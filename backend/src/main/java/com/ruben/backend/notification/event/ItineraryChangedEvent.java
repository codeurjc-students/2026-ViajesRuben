package com.ruben.backend.notification.event;

import com.ruben.backend.activity.entity.ActivityLogAction;
import java.util.List;

/**
 * Published when an activity is created, edited or deleted (A6). It carries the name, because a
 * deleted activity no longer exists when the event is handled. `changedFields` is only filled for
 * an edit.
 */
public record ItineraryChangedEvent(
    Long tripId,
    String changedBy,
    ActivityLogAction action,
    String activityName,
    List<String> changedFields) {}
