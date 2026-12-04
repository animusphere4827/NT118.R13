import {test,after} from 'node:test';
import assert from 'node:assert/strict';
import {randomUUID} from 'node:crypto';
import pg from 'pg';
import request from 'supertest';
import {applyMigrations} from '../backend/migration-runner.js';

const schema='learner_'+randomUUID().replaceAll('-','');
const bootstrap=new pg.Client({connectionString:process.env.DATABASE_URL});
await bootstrap.connect();await bootstrap.query('BEGIN');await bootstrap.query('CREATE SCHEMA '+schema);
await bootstrap.query('SET LOCAL search_path TO '+schema);await applyMigrations(bootstrap);await bootstrap.query('COMMIT');
const connection=new URL(process.env.DATABASE_URL);connection.searchParams.set('options','-c search_path='+schema+' -c TimeZone=UTC');process.env.DATABASE_URL=connection.toString();
const {app}=await import('../backend/app.js');const {query,insert,pool}=await import('../backend/db.js');
const {streaks}=await import('../backend/learner.js');const api=request(app);
after(async()=>{await pool.end();await bootstrap.query('DROP SCHEMA '+schema+' CASCADE');await bootstrap.end();});

test('Study analytics, verified grammar, badges and private mistake review',async t=>{
  const users=[];
  for(let i=0;i<2;i++){
    const credentials={email:'study'+i+'@example.com',password:'Study-password-1234'};
    const registered=await api.post('/api/auth/register').send({...credentials,full_name:'Student '+i});assert.equal(registered.status,201);
    const login=await api.post('/api/auth/login').send(credentials);assert.equal(login.status,200);
    users.push({id:registered.body.id,headers:{Authorization:'Bearer '+login.body.token}});
  }
  const own=users[0].headers,other=users[1].headers;
  await t.test('new learner has no invented scores or achievements and every route is authenticated',async()=>{
    for(const route of ['/api/learn/analytics','/api/learn/badges','/api/learn/mistakes','/api/learn/grammar/1/workspace'])assert.equal((await api.get(route)).status,401,route);
    assert.equal((await api.put('/api/auth/me/featured-badge').send({badge_code:null})).status,401);
    const stats=await api.get('/api/learn/analytics').set(own);assert.equal(stats.status,200,JSON.stringify(stats.body));
    assert.deepEqual(stats.body.reading_prediction,{estimated_correct:null,sample_count:0,questions_per_test:100});
    assert.equal(stats.body.accuracy,null);assert.equal(stats.body.current_streak,0);assert.deepEqual(stats.body.activity,[]);
    const badges=await api.get('/api/learn/badges').set(own);assert.equal(badges.status,200,JSON.stringify(badges.body));assert.equal(badges.body.unlocked_count,0);
    assert.equal((await api.put('/api/auth/me/featured-badge').set(own).send({badge_code:'FIRST_MOCK'})).status,409);
    assert.equal((await api.put('/api/auth/me/featured-badge').set(own).send({badge_code:'UNKNOWN'})).status,404);
    assert.equal((await api.put('/api/auth/me/featured-badge').set(own).send({badge_code:null,user_id:users[1].id})).status,422);
    assert.equal((await api.get('/api/learn/mistakes?page=0').set(own)).status,422);
  });
  await query("INSERT INTO toeic_parts(id,name,test_question_count) VALUES(5,'Part 5',30)");
  const topic=await insert("INSERT INTO grammar_topics(name,status) VALUES('Grammar','PUBLISHED')");
  const lesson=await insert("INSERT INTO grammar_lessons(topic_id,title,content,status) VALUES(?,'Present tense','Theory','PUBLISHED')",[topic]);
  const questions=[];
  for(let i=0;i<5;i++){
    const id=await insert("INSERT INTO questions(part_id,lesson_id,question_text,explanation,status) VALUES(5,?,?,?,'PUBLISHED')",[lesson,'Question '+i,'Private explanation '+i]);questions.push(id);
    for(const label of ['A','B','C','D'])await query('INSERT INTO question_options(question_id,label,option_text,is_correct) VALUES(?,?,?,?)',[id,label,'Option '+label,label==='A']);
  }
  await t.test('grammar completion needs coverage and an actual passing check, never a client score',async()=>{
    const workspace=await api.get('/api/learn/grammar/'+lesson+'/workspace').set(own);assert.equal(workspace.status,200);
    assert.equal(workspace.body.questions.length,5);assert.ok(!JSON.stringify(workspace.body.questions).includes('Private explanation'));assert.ok(!JSON.stringify(workspace.body.questions).includes('"is_correct"'));
    assert.equal((await api.put('/api/learn/grammar/'+lesson+'/progress').set(own).send({progress_percent:100})).status,409);
    for(const id of questions.slice(0,4))assert.equal((await api.post('/api/learn/grammar/'+lesson+'/check').set(own).send({question_id:id,label:'A'})).status,200);
    assert.equal((await api.get('/api/learn/grammar/'+lesson+'/workspace').set(own)).body.progress.passed,false);
    const result=await api.post('/api/learn/grammar/'+lesson+'/check').set(own).send({question_id:questions[4],label:'B'});
    assert.equal(result.body.is_correct,false);assert.equal(result.body.correct_label,'A');assert.equal(result.body.progress.passed,true);
    assert.equal((await query('SELECT progress_percent FROM user_grammar_progress WHERE user_id=? AND lesson_id=?',[users[0].id,lesson]))[0].progress_percent,100);
    assert.equal((await api.get('/api/learn/grammar/'+lesson+'/workspace').set(other)).body.progress.answered,0);
    assert.equal((await api.post('/api/learn/grammar/'+lesson+'/check').set(own).send({question_id:2147483647,label:'A'})).status,404);
    const completionTime=async()=>{
      const [progress]=await query('SELECT updated_at::text AS at FROM user_grammar_progress WHERE user_id=? AND lesson_id=?',
        [users[0].id,lesson]);
      return progress.at;
    };
    const completedAt=await completionTime();
    assert.equal((await api.put('/api/learn/grammar/'+lesson+'/progress').set(own).send({progress_percent:40})).status,204);
    assert.equal(await completionTime(),completedAt);
    assert.equal((await api.post('/api/learn/grammar/'+lesson+'/check').set(own).send({question_id:questions[0],label:'B'})).body.progress.passed,false);
    assert.equal((await api.put('/api/learn/grammar/'+lesson+'/progress').set(own).send({progress_percent:100})).status,204);
    assert.equal(await completionTime(),completedAt);
    await query("UPDATE grammar_topics SET status='DRAFT' WHERE id=?",[topic]);
    assert.equal((await api.get('/api/learn/grammar/'+lesson+'/exercises').set(own)).status,404);
    assert.equal((await api.get('/api/learn/grammar/'+lesson+'/workspace').set(own)).status,404);
    assert.equal((await api.post('/api/learn/grammar/'+lesson+'/check').set(own).send({question_id:questions[0],label:'A'})).status,404);
    await query("UPDATE grammar_topics SET status='PUBLISHED' WHERE id=?",[topic]);
  });
  const mock=await insert("INSERT INTO mock_tests(title,status) VALUES('Mini','PUBLISHED')");
  const practice=await insert("INSERT INTO practice_sets(part_id,title,status) VALUES(5,'Practice','PUBLISHED')");
  async function attempt(kind,correct,day='now()'){
    const table=kind==='mock'?'mock_test_attempts':'practice_attempts',answers=kind==='mock'?'mock_test_answers':'practice_answers',column=kind==='mock'?'mock_test_id':'practice_set_id';
    const id=await insert(`INSERT INTO ${table}(user_id,${column},content_title,status,total_questions,correct_count,accuracy,deadline_at,submitted_at,result)
      VALUES(?,?,'Test','SUBMITTED',1,?,?,now(),${day},?::jsonb)`,[users[0].id,kind==='mock'?mock:practice,correct?1:0,correct?100:0,JSON.stringify({correct_count:correct?1:0,total_questions:1,accuracy:correct?100:0})]);
    await query(`INSERT INTO ${answers}(attempt_id,question_id,position,snapshot,selected_label,is_correct) VALUES(?,?,1,?::jsonb,?,?)`,[id,questions[0],JSON.stringify({id:questions[0],part_id:5,question_type:'WORD_FORM',question_text:'Saved question',explanation:'Saved explanation',options:[{label:'A',option_text:'Correct',is_correct:true}]}),correct===null?null:correct?'A':'B',correct??false]);return id;
  }
  await t.test('analytics and mistakes use only submitted owned snapshots, a later correct answer resolves the mistake',async()=>{
    // Sớm hơn bài sau nhưng vẫn cùng ngày giờ Việt Nam, để chạy lúc 00:00-01:00 không tách thành hai ngày streak
    const wrong=await attempt('mock',false,"GREATEST(now()-interval '1 hour',(date_trunc('day',now() AT TIME ZONE 'Asia/Ho_Chi_Minh') AT TIME ZONE 'Asia/Ho_Chi_Minh'))");
    let mistakes=await api.get('/api/learn/mistakes').set(own);assert.equal(mistakes.status,200,JSON.stringify(mistakes.body));assert.equal(mistakes.body.total,1);assert.equal(mistakes.body.rows[0].attempt_id,wrong);assert.equal(mistakes.body.rows[0].explanation,'Saved explanation');
    assert.equal((await api.get('/api/learn/mistakes?page=999').set(own)).body.total,1);
    assert.equal((await api.get('/api/learn/mistakes').set(other)).body.total,0);
    // Làm lại câu sai: không lộ đáp án, đúng liên tiếp 2 lần thì câu rời sổ
    const retryBase='/api/learn/mistakes/'+questions[0];
    assert.equal((await api.get(retryBase).set(other)).status,404);
    const retryView=await api.get(retryBase).set(own);
    assert.equal(retryView.status,200,JSON.stringify(retryView.body));
    assert.equal(retryView.body.correct_streak,0);
    assert.ok(retryView.body.question.options.every(o=>!('is_correct' in o)));
    assert.ok(!('explanation' in retryView.body.question));
    assert.equal((await api.post(retryBase+'/retry').set(own).send({label:'B'})).status,422);
    assert.equal((await api.post(retryBase+'/retry').set(other).send({label:'A'})).status,404);
    const firstRetry=await api.post(retryBase+'/retry').set(own).send({label:'A'});
    assert.equal(firstRetry.status,200,JSON.stringify(firstRetry.body));
    assert.equal(firstRetry.body.is_correct,true);
    assert.equal(firstRetry.body.correct_streak,1);
    assert.equal(firstRetry.body.resolved,false);
    assert.equal(firstRetry.body.explanation,'Saved explanation');
    mistakes=await api.get('/api/learn/mistakes').set(own);
    assert.equal(mistakes.body.total,1);
    assert.equal(mistakes.body.rows[0].correct_streak,1);
    const secondRetry=await api.post(retryBase+'/retry').set(own).send({label:'A'});
    assert.equal(secondRetry.body.resolved,true);
    assert.equal((await api.get('/api/learn/mistakes').set(own)).body.total,0);
    await attempt('practice',true);
    await attempt('mock',null);
    mistakes=await api.get('/api/learn/mistakes').set(own);assert.equal(mistakes.body.total,0);
    const stats=await api.get('/api/learn/analytics').set(own);assert.equal(stats.body.total_questions,2);assert.equal(stats.body.accuracy,50);assert.equal(stats.body.by_part[0].correct,1);assert.equal(stats.body.current_streak,1);
    assert.equal((await api.get('/api/learn/analytics').set(other)).body.total_questions,0);

    const partial=await attempt('practice',true);
    await query('UPDATE practice_attempts SET total_questions=2,accuracy=50,result=?::jsonb WHERE id=?',
      [JSON.stringify({correct_count:1,total_questions:2,accuracy:50}),partial]);
    const [saved]=await query('SELECT snapshot FROM practice_answers WHERE attempt_id=?',[partial]);
    await query(`INSERT INTO practice_answers(attempt_id,question_id,position,snapshot,is_correct)
      VALUES(?,?,2,?::jsonb,FALSE)`,[partial,questions[1],JSON.stringify({...saved.snapshot,id:questions[1]})]);
    const remaining=await api.get('/api/learn/mistakes').set(own);
    assert.equal(remaining.body.total,1);
    assert.equal(remaining.body.rows[0].question_id,questions[1]);
    assert.equal(remaining.body.rows[0].selected_label,null);
  });
  await t.test('concurrent badge checks award once, featured badges are owned and notifications delete privately',async()=>{
    const responses=await Promise.all([api.get('/api/learn/badges').set(own),api.get('/api/learn/badges').set(own),api.get('/api/learn/badges').set(own)]);
    assert.ok(responses.every(r=>r.status===200),JSON.stringify(responses.map(r=>r.body)));
    assert.equal(responses[0].body.unlocked_count,1);
    assert.equal((await query("SELECT COUNT(*) AS n FROM notifications WHERE user_id=? AND type='ACHIEVEMENT'",[users[0].id]))[0].n,1);
    assert.equal((await api.put('/api/auth/me/featured-badge').set(own).send({badge_code:'FIRST_MOCK'})).status,204);
    assert.equal((await api.get('/api/learn/badges').set(own)).body.featured_code,'FIRST_MOCK');
    assert.equal((await api.get('/api/learn/badges').set(other)).body.featured_code,null);
    const [notification]=await query('SELECT id FROM notifications WHERE user_id=?',[users[0].id]);
    assert.equal((await api.delete('/api/learn/notifications/'+notification.id).set(other)).status,404);
    assert.equal((await api.delete('/api/learn/notifications/'+notification.id).set(own)).status,204);
    await api.get('/api/learn/badges').set(own);
    assert.equal((await query("SELECT COUNT(*) AS n FROM notifications WHERE user_id=? AND type='ACHIEVEMENT'",[users[0].id]))[0].n,0);
  });
  await t.test('reviewing a flashcard again or deleting its deck preserves previous study days',async()=>{
    const deck=await insert("INSERT INTO flashcard_decks(user_id,name) VALUES(?,'Study day deck')",[users[0].id]);
    const card=await insert("INSERT INTO flashcards(deck_id,front_text,back_text) VALUES(?,'invoice','hóa đơn')",[deck]);
    await query("UPDATE flashcards SET last_reviewed_at=clock_timestamp()-interval '1 day' WHERE id=?",[card]);
    assert.equal((await api.post('/api/learn/cards/'+card+'/review').set(own).send({quality:5})).status,200);
    assert.equal((await query('SELECT COUNT(*) AS n FROM flashcard_review_days WHERE user_id=?',[users[0].id]))[0].n,2);
    assert.equal((await api.delete('/api/learn/decks/'+deck).set(own)).status,204);
    assert.equal((await query('SELECT COUNT(*) AS n FROM flashcard_review_days WHERE user_id=?',[users[0].id]))[0].n,2);
    assert.equal((await api.get('/api/learn/analytics').set(own)).body.current_streak,2);
  });
  await t.test('Reading estimate uses the latest eligible attempt per test, caps the sample and isolates learners',async()=>{
    const readingParts = [{part_id:5,total_questions:30},{part_id:6,total_questions:16},{part_id:7,total_questions:54}];
    const testIds = [];
    for(let i=0;i<6;i++) testIds.push(await insert("INSERT INTO mock_tests(title,status) VALUES(?,'PUBLISHED')",['Estimate '+i]));

    async function submit(testId, correct, daysAgo, {
      userId=users[0].id, answered=true, status='SUBMITTED', total=100, minutes=75, byPart=readingParts
    }={}) {
      const submittedAt = status==='SUBMITTED' ? new Date(Date.UTC(2026,9,31-daysAgo,2)).toISOString() : null;
      const result = submittedAt ? JSON.stringify({by_part:byPart}) : null;
      const id=await insert(`WITH timing AS (SELECT ?::timestamptz AS submitted)
        INSERT INTO mock_test_attempts(user_id,mock_test_id,content_title,status,total_questions,correct_count,started_at,deadline_at,submitted_at,result)
        SELECT ?,?,'Estimate',?,?,?,COALESCE(submitted,now())-interval '20 minutes',
          COALESCE(submitted,now())-interval '20 minutes'+make_interval(mins=>?::integer),submitted,?::jsonb FROM timing`,
      [submittedAt,userId,testId,status,total,correct,minutes,result]);
      if(answered) await query("INSERT INTO mock_test_answers(attempt_id,question_id,position,snapshot,selected_label,is_correct) VALUES(?,?,1,'{}'::jsonb,'A',TRUE)",
        [id,questions[0]]);
    }

    await submit(testIds[0],0,7);
    await submit(testIds[1],10,6);
    await submit(testIds[2],20,5);
    await submit(testIds[3],30,4);
    await submit(testIds[4],40,3);
    await submit(testIds[5],50,2);
    await submit(testIds[5],55,1);
    await submit(testIds[5],100,0,{answered:false});
    await submit(testIds[5],100,0,{status:'IN_PROGRESS'});
    await submit(testIds[5],100,0,{total:99});
    await submit(testIds[5],100,0,{minutes:45});
    await submit(testIds[5],100,0,{byPart:[{part_id:5,total_questions:100}]});
    await submit(testIds[5],90,0,{userId:users[1].id});

    const estimate=async headers=>{
      const response=await api.get('/api/learn/analytics').set(headers);
      assert.equal(response.status,200,JSON.stringify(response.body));
      return response.body.reading_prediction;
    };
    assert.deepEqual(await estimate(own),{estimated_correct:31,sample_count:5,questions_per_test:100});
    assert.deepEqual(await estimate(other),{estimated_correct:90,sample_count:1,questions_per_test:100});
  });

  await t.test('admin can edit badge display details and view recipients without changing earned progress',async()=>{
    const credentials={email:'badge-admin@example.com',password:'Study-password-1234'};
    const account=await api.post('/api/auth/register').send({...credentials,full_name:'Badge admin'});
    assert.equal(account.status,201);
    await query("UPDATE users SET role='ADMIN' WHERE id=?",[account.body.id]);
    const login=await api.post('/api/auth/login').send(credentials);
    assert.equal(login.status,200);
    const admin={Authorization:'Bearer '+login.body.token};

    assert.equal((await api.get('/api/admin/badges').set(own)).status,403);
    const catalog=await api.get('/api/admin/badges').set(admin);
    assert.equal(catalog.status,200);
    const badge=catalog.body.rows.find(row=>row.code==='FIRST_MOCK');
    assert.equal(badge.earned_count,1);
    const route='/api/admin/badges/'+badge.id;
    assert.equal((await api.get(route+'/recipients').set(other)).status,403);
    const recipients=await api.get(route+'/recipients?limit=1').set(admin);
    assert.equal(recipients.status,200);
    assert.equal(recipients.body.total,1);
    assert.deepEqual(recipients.body.rows.map(({user_id,featured})=>({user_id,featured})),[{user_id:users[0].id,featured:true}]);
    assert.deepEqual((await api.get(route+'/recipients?page=2').set(admin)).body.rows,[]);
    assert.equal((await api.get('/api/admin/badges/2147483647/recipients').set(admin)).status,404);

    const update={name:'Đã thi Reading',description:'Hoàn thành một lượt thi thử Reading.'};
    const version={'If-Match':badge.edit_version};
    assert.equal((await api.put(route).set(own).set(version).send(update)).status,403);
    assert.equal((await api.put(route).set(admin).send(update)).status,428);
    assert.equal((await api.put(route).set(admin).set(version).send({...update,target:99})).status,422);
    const saved=await api.put(route).set(admin).set(version).send(update);
    assert.equal(saved.status,200,JSON.stringify(saved.body));
    assert.equal(saved.body.name,update.name);
    assert.equal((await api.put(route).set(admin).set(version).send({name:'Old edit',description:'Old version'})).status,409);
    const earned=await api.get('/api/learn/badges').set(own);
    const shown=earned.body.rows.find(row=>row.code===badge.code);
    assert.equal(shown.name,update.name);
    assert.equal(shown.description,update.description);
    assert.equal(shown.target,1);
    assert.equal(shown.unlocked,true);
    assert.equal(earned.body.featured_code,badge.code);
    assert.equal((await query("SELECT COUNT(*) AS n FROM audit_logs WHERE resource='badge_definitions' AND record_id=?",[badge.id]))[0].n,1);

    await query("UPDATE users SET status='LOCKED' WHERE id=?",[users[1].id]);
    const notice={type:'SYSTEM',title:'Thông báo cho học viên',body:'Nội dung kiểm thử'};
    const sent=await api.post('/api/admin/notifications/broadcast').set(admin).send(notice);
    assert.equal(sent.status,201);
    assert.equal(sent.body.sent,1);
    const inbox=await api.get('/api/learn/notifications').set(own);
    assert.equal(inbox.status,200);
    assert.ok(inbox.body.rows.some(row=>row.title===notice.title && row.body===notice.body));
    assert.deepEqual(await query('SELECT user_id FROM notifications WHERE title=?',[notice.title]),[{user_id:users[0].id}]);
  });

  await t.test('streaks deduplicate dates, tolerate yesterday, and reset across gaps',()=>{
    assert.deepEqual(streaks(['2026-10-27','2026-10-28','2026-10-28','2026-10-29'],'2026-10-30'),{current_streak:3,longest_streak:3});
    assert.deepEqual(streaks(['2026-10-27','2026-10-28','2026-10-29'],'2026-10-31'),{current_streak:0,longest_streak:3});
    assert.deepEqual(streaks([],'2026-10-31'),{current_streak:0,longest_streak:0});
  });
});
