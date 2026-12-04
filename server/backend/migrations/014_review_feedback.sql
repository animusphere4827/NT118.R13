-- Kiểm tra từ vựng chấm từng câu ngay (kiểu Duolingo): câu đã kiểm tra thì khóa đáp án,
-- lúc nộp bài dùng đáp án đã khóa để không sửa lại sau khi đã thấy đáp án đúng.
ALTER TABLE vocabulary_lesson_checks
  ADD COLUMN locked_answers JSONB NOT NULL DEFAULT '{}'::jsonb
  CHECK (jsonb_typeof(locked_answers)='object');

-- Làm lại câu sai trong sổ câu sai: đúng liên tiếp 2 lần (sau lần làm sai gần nhất) thì câu rời sổ.
CREATE TABLE mistake_retries (
  user_id         INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  question_id     INTEGER NOT NULL REFERENCES questions(id) ON DELETE CASCADE,
  correct_streak  INTEGER NOT NULL DEFAULT 0 CHECK (correct_streak>=0),
  last_label      CHAR(1) CHECK (last_label IN ('A','B','C','D')),
  updated_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
  PRIMARY KEY (user_id,question_id)
);
