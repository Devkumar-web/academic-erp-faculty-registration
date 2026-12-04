export const weekdays = ["", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"];
export function conflicts(course, selected) {
  return selected.find((other) =>
    other.meetings.some((a) =>
      course.meetings.some(
        (b) =>
          a.day === b.day && a.startTime < b.endTime && b.startTime < a.endTime,
      ),
    ),
  );
}
export function meetingLabel(m) {
  return (
    weekdays[m.day] +
    " " +
    m.startTime.slice(0, 5) +
    "–" +
    m.endTime.slice(0, 5)
  );
}
