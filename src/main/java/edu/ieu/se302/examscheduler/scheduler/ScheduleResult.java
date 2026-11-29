package edu.ieu.se302.examscheduler.scheduler;

import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.Schedule;

import java.util.List;

/**
 * What the scheduler returns: the schedule it made and the courses it could not place.
 * If {@link #isComplete()} is false, the program shows "no solution" for those courses
 * and the user can add days or slots and try again (FR-15).
 */
public class ScheduleResult {

    private final Schedule schedule;
    private final List<Course> unplacedCourses;

    public ScheduleResult(Schedule schedule, List<Course> unplacedCourses) {
        this.schedule = schedule;
        this.unplacedCourses = List.copyOf(unplacedCourses);
    }

    public Schedule getSchedule() {
        return schedule;
    }

    /** Courses that have no exam because no slot or classroom kept all the rules. */
    public List<Course> getUnplacedCourses() {
        return unplacedCourses;
    }

    /** True if every course got an exam. */
    public boolean isComplete() {
        return unplacedCourses.isEmpty();
    }
}
