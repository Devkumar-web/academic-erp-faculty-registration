INSERT INTO departments (name) VALUES ('Computer Science'), ('Electronics & Communication'), ('Mathematics');
INSERT INTO courses (course_code, name) VALUES
 ('CS501','Database Systems'), ('CS502','Computer Networks'), ('CS503','Software Architecture'),
 ('CS504','Distributed Systems'), ('EC501','Digital Signal Processing'), ('MA501','Applied Probability');
INSERT INTO course_schedule (course_id, day, start_time, end_time, room, building)
SELECT c.course_id, m.day, m.starts::time, m.ends::time, m.room, 'Academic Block'
FROM (VALUES
 ('CS501',1,'09:00','10:00','A201'), ('CS501',3,'09:00','10:00','A201'),
 ('CS502',2,'11:00','12:00','A103'), ('CS502',4,'11:00','12:00','A103'),
 ('CS503',3,'09:30','10:30','A204'), ('CS504',1,'10:00','11:00','A202'),
 ('EC501',5,'14:00','15:30','B105'), ('MA501',1,'09:00','10:00','C101')
) AS m(code,day,starts,ends,room) JOIN courses c ON c.course_code=m.code;
