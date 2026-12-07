
-- Class Management: student enrollment requests.

CREATE TABLE enrollment_requests (
  id          SERIAL PRIMARY KEY,
  student_id  INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  class_id    INTEGER NOT NULL REFERENCES classrooms(id) ON DELETE CASCADE,
  status      TEXT NOT NULL DEFAULT 'PENDING'
              CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
  reviewed_by INTEGER REFERENCES users(id) ON DELETE RESTRICT,
  reviewed_at TIMESTAMPTZ,
  created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),

  CONSTRAINT enrollment_review_consistency CHECK (
    (status = 'PENDING'
      AND reviewed_by IS NULL
      AND reviewed_at IS NULL)
    OR
    (status IN ('APPROVED', 'REJECTED')
      AND reviewed_by IS NOT NULL
      AND reviewed_at IS NOT NULL)
  )
);

-- Prevent duplicate pending requests for the same student and class.
CREATE UNIQUE INDEX enrollment_requests_pending_unique
ON enrollment_requests(student_id, class_id)
WHERE status = 'PENDING';

-- Index for retrieving requests by class and status.
CREATE INDEX enrollment_requests_class_status_idx
ON enrollment_requests(class_id, status);

-- Index for retrieving requests by student.
CREATE INDEX enrollment_requests_student_idx
ON enrollment_requests(student_id, created_at DESC);
