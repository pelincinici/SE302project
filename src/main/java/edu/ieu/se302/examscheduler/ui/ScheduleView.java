package edu.ieu.se302.examscheduler.ui;

import edu.ieu.se302.examscheduler.service.ScheduleService;

import javafx.scene.Node;

/**
 * One of the four view tabs of the main window (FR-5 to FR-8): Classroom, Student, Course and
 * Day View. The main window calls {@link #refresh(ScheduleService)} after a schedule is created
 * or the data changes; the view then reads {@link ScheduleService#getLastResult()} (null if there
 * is no schedule).
 */
public interface ScheduleView {

    /** The content of the tab. */
    Node getNode();

    /** Shows the last schedule of the service, or an empty view if there is none. */
    void refresh(ScheduleService service);
}
