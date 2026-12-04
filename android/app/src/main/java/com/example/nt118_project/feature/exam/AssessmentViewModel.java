package com.example.nt118_project.feature.exam;

import com.example.nt118_project.core.study.StudyApi;
import com.example.nt118_project.core.study.StudyJson;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.ViewModel;
import com.example.nt118_project.App;
import com.google.gson.*;
import com.example.nt118_project.core.common.ServerTime;
import java.util.*;
import retrofit2.Call;
import static com.example.nt118_project.core.study.StudyJson.*;

public final class AssessmentViewModel extends ViewModel {
    public final MutableLiveData<Integer> changes=new MutableLiveData<>(0);
    public JsonObject data;
    public String kind="mock",error;
    public boolean loading,saving,submitting,conflict;
    public long attemptId,contentId;
    public int index;
    private final SavedStateHandle state;
    private final StudyApi api=App.container().apiClient.create(StudyApi.class);
    private final SharedPreferences prefs=App.container().applicationContext.getSharedPreferences("study_drafts",0);
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final AttemptDraft draft=new AttemptDraft();
    private final List<Call<?>> calls=new ArrayList<>();
    private long version,deadlineElapsed,lastExpiryCheck;
    private final long ownerId=App.container().session.currentUser().getValue()==null?0:App.container().session.currentUser().getValue().id;
    private boolean reloadAfterSave,submitAfterSave;
    private final Runnable saveTask=this::save;
    public AssessmentViewModel(SavedStateHandle state){this.state=state;index=state.get("index")==null?0:state.get("index");}
    private String key(){return App.container().config.baseUrl+":"+ownerId+":"+kind+":"+attemptId;}
    private void changed(){changes.setValue(changes.getValue()+1);}
    private <T> void call(Call<T> call,java.util.function.Consumer<T> success,java.util.function.Consumer<com.example.nt118_project.core.common.Resource<T>> failure){
        calls.add(call);App.container().apiCalls.enqueue(call,result->{calls.remove(call);if(call.isCanceled())return;if(result.isSuccess())success.accept(result.data);else failure.accept(result);});
    }
    public void prepare(String type,long content,long suppliedId){
        if(data!=null||loading)return;
        kind=Arrays.asList("mock","practice","quiz").contains(type)?type:"mock";contentId=content;
        Long saved=state.get("attemptId");attemptId=saved==null?suppliedId:saved;
        if(attemptId>0){refresh();return;}
        if(contentId<=0){error="Chọn một bộ luyện hoặc một bài trong lịch sử.";changed();return;}
        loading=true;changed();
        Map<String,String> filters=new HashMap<>();filters.put("content_id",String.valueOf(contentId));filters.put("status","IN_PROGRESS");
        call(api.history(kind,1,1,filters),history->{
            loading=false;JsonArray rows=rows(history,"rows");
            if(rows.size()>0){attemptId=number(rows.get(0).getAsJsonObject(),"id");state.set("attemptId",attemptId);refresh();}
            else {
                loading=true;
                Call<JsonObject> metadata=kind.equals("quiz")?api.quiz(contentId):api.content(kind.equals("mock")?"mock_tests":"practice_sets",contentId);
                call(metadata,parent->{loading=false;data=parent;data.addProperty("ready",true);changed();},failure->{loading=false;error=failure.message;changed();});
            }
        },failure->{loading=false;error=failure.message;changed();});
    }
    public void start(){
        if(loading)return;loading=true;error=null;changed();
        Call<JsonObject> request=kind.equals("quiz")?api.startQuiz(contentId,new JsonObject()):api.start(kind,contentId,new JsonObject());
        call(request,result->{attemptId=number(result,"id");state.set("attemptId",attemptId);loading=false;refresh();},failure->{
            loading=false;data=null;error=failure.message;changed();
        });
    }
    public JsonArray questions(){return rows(data,"questions");}
    public JsonObject attempt(){return data!=null&&data.has("attempt")?data.getAsJsonObject("attempt"):new JsonObject();}
    public boolean submitted(){return value(attempt(),"status").equals("SUBMITTED");}
    public long remaining(){return AttemptDraft.remaining(deadlineElapsed,SystemClock.elapsedRealtime());}
    private boolean anchor(JsonObject response) {
        if (submitted()) return true;
        Date server = ServerTime.parse(value(response, "server_time"));
        Date deadline = ServerTime.parse(value(attempt(), "deadline_at"));
        if (server == null || deadline == null) {
            error = "Không đọc được thời hạn bài làm. Hãy tải lại bài.";
            return false;
        }
        deadlineElapsed = SystemClock.elapsedRealtime() + Math.max(0, deadline.getTime() - server.getTime());
        return true;
    }
    public void refresh(){
        if(loading||submitting)return;if(saving){reloadAfterSave=true;return;}
        if(attemptId<=0){data=null;prepare(kind,contentId,0);return;}
        loading=true;error=null;changed();
        call(api.attempt(kind,attemptId),response->{
            data=response;loading=false;version=number(attempt(),"answer_version");
            if (!anchor(response)) {
                data = null;
                changed();
                return;
            }
            String stored=prefs.getString(key(),null);draft.clear();conflict=false;
            if(submitted()){prefs.edit().remove(key()).apply();}
            else if(stored!=null&&!kind.equals("quiz")){
                try{JsonObject saved=JsonParser.parseString(stored).getAsJsonObject();draft.restore(rows(saved,"answers"));
                    conflict=!draft.isEmpty()&&number(saved,"version")!=version;if(!conflict)draft.apply(questions());
                }catch(RuntimeException ignored){prefs.edit().remove(key()).apply();}
            }
            index=Math.min(index,Math.max(0,questions().size()-1));changed();
            if(!draft.isEmpty()&&!conflict)handler.postDelayed(saveTask,600);
        },failure->{loading=false;error=failure.message;changed();});
    }
    private void persist(){if(kind.equals("quiz"))return;JsonObject saved=new JsonObject();saved.addProperty("version",version);saved.add("answers",draft.snapshot());prefs.edit().putString(key(),saved.toString()).commit();}
    public void choose(String label,boolean marked){choose(index,label,marked);}
    /** Chọn đáp án cho câu ở vị trí at (màn Reading hiện cả nhóm câu chung đoạn văn). */
    public void choose(int at,String label,boolean marked){
        if(submitted()||submitting||loading||conflict||at<0||at>=questions().size())return;
        JsonObject question=questions().get(at).getAsJsonObject();
        draft.put(number(question,"id"),label,marked);draft.apply(questions());persist();
        handler.removeCallbacks(saveTask);handler.postDelayed(saveTask,600);changed();
    }
    public void resolveConflict(boolean keepLocal){conflict=false;if(keepLocal)draft.apply(questions());else draft.clear();persist();changed();if(!draft.isEmpty())save();}
    public void move(int next){if(loading||submitting)return;index=Math.max(0,Math.min(next,questions().size()-1));state.set("index",index);changed();}
    public void save(){
        if(saving||loading||submitting||submitted()||conflict||draft.isEmpty()||kind.equals("quiz"))return;
        if(remaining()==0){expire();return;}
        JsonArray sent=draft.snapshot();JsonObject body=new JsonObject();body.addProperty("answer_version",version);body.add("answers",sent);
        saving=true;error=null;changed();
        call(api.save(kind,attemptId,body),result->{
            saving=false;version=number(result,"answer_version");attempt().addProperty("answer_version",version);if(!anchor(result))reloadAfterSave=true;draft.acknowledge(sent);persist();
            if(reloadAfterSave){reloadAfterSave=false;refresh();return;}
            if(!draft.isEmpty()){handler.postDelayed(saveTask,100);changed();return;}
            changed();if(submitAfterSave){submitAfterSave=false;finish();}
        },failure->{saving=false;submitAfterSave=false;error=failure.message;if(failure.code==409)refresh();else changed();});
    }
    public void finish(){
        if(submitted()||submitting||loading||conflict)return;
        if(saving||!draft.isEmpty()){submitAfterSave=true;if(!saving)save();return;}
        submitting=true;error=null;changed();JsonObject body=new JsonObject();
        if(!kind.equals("quiz"))body.addProperty("answer_version",version);
        call(api.submit(kind,attemptId,body),result->{submitting=false;draft.clear();prefs.edit().remove(key()).apply();refresh();},failure->{
            submitting=false;error=failure.message;if(failure.code==409||failure.code==0)refresh();else changed();
        });
    }
    public void expire(){
        long now=SystemClock.elapsedRealtime();
        if(data==null||submitted()||attemptId<=0||loading||submitting||!AttemptDraft.expiryCheckDue(remaining(),lastExpiryCheck,now))return;
        lastExpiryCheck=now;refresh();
    }
    public JsonElement quizDraft(){String saved=state.get("quizDraft:"+index);return saved==null?JsonNull.INSTANCE:JsonParser.parseString(saved);}
    public void rememberQuiz(JsonElement value){if(loading||submitting||submitted())return;state.set("quizDraft:"+index,value.toString());}
    public void checkQuiz(JsonElement answer){
        if(loading||submitting||submitted())return;
        String validation=QuizInput.error(questions().get(index).getAsJsonObject(),answer);
        if(validation!=null){error=validation;changed();return;}
        rememberQuiz(answer);loading=true;error=null;changed();
        long questionId=number(questions().get(index).getAsJsonObject(),"id");
        JsonObject body=new JsonObject();body.addProperty("question_id",questionId);body.add("answer",answer);
        call(api.checkQuiz(attemptId,body),feedback->{loading=false;if(!StudyJson.applyQuizFeedback(questions(),questionId,feedback)){refresh();return;}changed();},failure->{
            loading=false;error=failure.message;if(failure.code==409||failure.code==0)refresh();else changed();
        });
    }
    /** Lần nộp trước của cùng đề (null: chưa tải; JsonObject rỗng: không có lần trước). */
    public JsonObject previous;
    private boolean previousLoading;

    /** Tìm lần nộp gần nhất của cùng đề, bắt đầu trước bài vừa nộp, để so sánh tiến bộ. */
    public void loadPrevious(){
        if(previous!=null||previousLoading||kind.equals("quiz")||!submitted())return;
        long content=number(attempt(),kind.equals("practice")?"practice_set_id":"mock_test_id");
        if(content<=0){previous=new JsonObject();changed();return;}
        Map<String,String> filters=new HashMap<>();filters.put("content_id",String.valueOf(content));filters.put("status","SUBMITTED");
        previousLoading=true;
        call(api.history(kind,1,20,filters),history->{
            previousLoading=false;previous=new JsonObject();
            Date current=ServerTime.parse(value(attempt(),"started_at"));
            for(JsonElement item:rows(history,"rows")){
                JsonObject row=item.getAsJsonObject();
                if(number(row,"id")==attemptId)continue;
                Date started=ServerTime.parse(value(row,"started_at"));
                if(current!=null&&started!=null&&!started.before(current))continue;
                previous=row;break;
            }
            changed();
        },failure->{previousLoading=false;previous=new JsonObject();changed();});
    }
    @Override protected void onCleared(){handler.removeCallbacksAndMessages(null);for(Call<?> call:calls)call.cancel();calls.clear();}
}
