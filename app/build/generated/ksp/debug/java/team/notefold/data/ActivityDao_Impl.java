package team.notefold.data;

import android.database.Cursor;
import android.os.CancellationSignal;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.CoroutinesRoom;
import androidx.room.EntityDeletionOrUpdateAdapter;
import androidx.room.EntityInsertionAdapter;
import androidx.room.RoomDatabase;
import androidx.room.RoomSQLiteQuery;
import androidx.room.SharedSQLiteStatement;
import androidx.room.util.CursorUtil;
import androidx.room.util.DBUtil;
import androidx.sqlite.db.SupportSQLiteStatement;
import java.lang.Class;
import java.lang.Exception;
import java.lang.Integer;
import java.lang.Object;
import java.lang.Override;
import java.lang.String;
import java.lang.SuppressWarnings;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import javax.annotation.processing.Generated;
import kotlin.Unit;
import kotlin.coroutines.Continuation;
import kotlinx.coroutines.flow.Flow;

@Generated("androidx.room.RoomProcessor")
@SuppressWarnings({"unchecked", "deprecation"})
public final class ActivityDao_Impl implements ActivityDao {
  private final RoomDatabase __db;

  private final EntityInsertionAdapter<ActivityEntity> __insertionAdapterOfActivityEntity;

  private final EntityInsertionAdapter<DraftEntity> __insertionAdapterOfDraftEntity;

  private final EntityInsertionAdapter<PatchEntity> __insertionAdapterOfPatchEntity;

  private final EntityInsertionAdapter<GuideState> __insertionAdapterOfGuideState;

  private final EntityDeletionOrUpdateAdapter<ActivityEntity> __updateAdapterOfActivityEntity;

  private final SharedSQLiteStatement __preparedStmtOfDelete;

  private final SharedSQLiteStatement __preparedStmtOfDeleteDraft;

  private final SharedSQLiteStatement __preparedStmtOfDeleteRelated;

  public ActivityDao_Impl(@NonNull final RoomDatabase __db) {
    this.__db = __db;
    this.__insertionAdapterOfActivityEntity = new EntityInsertionAdapter<ActivityEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR ABORT INTO `activities` (`id`,`title`,`time`,`time_start`,`time_end`,`place`,`people`,`about_me`,`source_text`,`source_hash`,`status`,`created_at`,`updated_at`,`revision`,`reminder_minutes`,`answers_json`,`origin`,`adjusted_json`) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final ActivityEntity entity) {
        statement.bindString(1, entity.getId());
        statement.bindString(2, entity.getTitle());
        statement.bindString(3, entity.getTime());
        if (entity.getTime_start() == null) {
          statement.bindNull(4);
        } else {
          statement.bindString(4, entity.getTime_start());
        }
        if (entity.getTime_end() == null) {
          statement.bindNull(5);
        } else {
          statement.bindString(5, entity.getTime_end());
        }
        statement.bindString(6, entity.getPlace());
        statement.bindString(7, entity.getPeople());
        final int _tmp = entity.getAbout_me() ? 1 : 0;
        statement.bindLong(8, _tmp);
        statement.bindString(9, entity.getSource_text());
        statement.bindString(10, entity.getSource_hash());
        statement.bindString(11, entity.getStatus());
        statement.bindLong(12, entity.getCreated_at());
        statement.bindLong(13, entity.getUpdated_at());
        statement.bindLong(14, entity.getRevision());
        statement.bindLong(15, entity.getReminder_minutes());
        statement.bindString(16, entity.getAnswers_json());
        statement.bindString(17, entity.getOrigin());
        statement.bindString(18, entity.getAdjusted_json());
      }
    };
    this.__insertionAdapterOfDraftEntity = new EntityInsertionAdapter<DraftEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR REPLACE INTO `drafts` (`id`,`activity_id`,`content`,`updated_at`) VALUES (?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final DraftEntity entity) {
        statement.bindString(1, entity.getId());
        if (entity.getActivity_id() == null) {
          statement.bindNull(2);
        } else {
          statement.bindString(2, entity.getActivity_id());
        }
        statement.bindString(3, entity.getContent());
        statement.bindLong(4, entity.getUpdated_at());
      }
    };
    this.__insertionAdapterOfPatchEntity = new EntityInsertionAdapter<PatchEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR ABORT INTO `patches` (`id`,`activity_id`,`supplement_text`,`changes_json`,`processed_at`,`revision`,`kind`,`reverses_id`,`answers_json`) VALUES (?,?,?,?,?,?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final PatchEntity entity) {
        statement.bindString(1, entity.getId());
        statement.bindString(2, entity.getActivity_id());
        statement.bindString(3, entity.getSupplement_text());
        statement.bindString(4, entity.getChanges_json());
        statement.bindLong(5, entity.getProcessed_at());
        statement.bindLong(6, entity.getRevision());
        statement.bindString(7, entity.getKind());
        if (entity.getReverses_id() == null) {
          statement.bindNull(8);
        } else {
          statement.bindString(8, entity.getReverses_id());
        }
        statement.bindString(9, entity.getAnswers_json());
      }
    };
    this.__insertionAdapterOfGuideState = new EntityInsertionAdapter<GuideState>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR REPLACE INTO `guide_state` (`id`,`baseDone`,`supplementDone`,`questionDone`,`pendingActivityId`) VALUES (?,?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final GuideState entity) {
        statement.bindLong(1, entity.getId());
        final int _tmp = entity.getBaseDone() ? 1 : 0;
        statement.bindLong(2, _tmp);
        final int _tmp_1 = entity.getSupplementDone() ? 1 : 0;
        statement.bindLong(3, _tmp_1);
        final int _tmp_2 = entity.getQuestionDone() ? 1 : 0;
        statement.bindLong(4, _tmp_2);
        if (entity.getPendingActivityId() == null) {
          statement.bindNull(5);
        } else {
          statement.bindString(5, entity.getPendingActivityId());
        }
      }
    };
    this.__updateAdapterOfActivityEntity = new EntityDeletionOrUpdateAdapter<ActivityEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "UPDATE OR ABORT `activities` SET `id` = ?,`title` = ?,`time` = ?,`time_start` = ?,`time_end` = ?,`place` = ?,`people` = ?,`about_me` = ?,`source_text` = ?,`source_hash` = ?,`status` = ?,`created_at` = ?,`updated_at` = ?,`revision` = ?,`reminder_minutes` = ?,`answers_json` = ?,`origin` = ?,`adjusted_json` = ? WHERE `id` = ?";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final ActivityEntity entity) {
        statement.bindString(1, entity.getId());
        statement.bindString(2, entity.getTitle());
        statement.bindString(3, entity.getTime());
        if (entity.getTime_start() == null) {
          statement.bindNull(4);
        } else {
          statement.bindString(4, entity.getTime_start());
        }
        if (entity.getTime_end() == null) {
          statement.bindNull(5);
        } else {
          statement.bindString(5, entity.getTime_end());
        }
        statement.bindString(6, entity.getPlace());
        statement.bindString(7, entity.getPeople());
        final int _tmp = entity.getAbout_me() ? 1 : 0;
        statement.bindLong(8, _tmp);
        statement.bindString(9, entity.getSource_text());
        statement.bindString(10, entity.getSource_hash());
        statement.bindString(11, entity.getStatus());
        statement.bindLong(12, entity.getCreated_at());
        statement.bindLong(13, entity.getUpdated_at());
        statement.bindLong(14, entity.getRevision());
        statement.bindLong(15, entity.getReminder_minutes());
        statement.bindString(16, entity.getAnswers_json());
        statement.bindString(17, entity.getOrigin());
        statement.bindString(18, entity.getAdjusted_json());
        statement.bindString(19, entity.getId());
      }
    };
    this.__preparedStmtOfDelete = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM activities WHERE id=?";
        return _query;
      }
    };
    this.__preparedStmtOfDeleteDraft = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM drafts WHERE id=?";
        return _query;
      }
    };
    this.__preparedStmtOfDeleteRelated = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM drafts WHERE activity_id=?";
        return _query;
      }
    };
  }

  @Override
  public Object create(final ActivityEntity value, final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __insertionAdapterOfActivityEntity.insert(value);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object saveDraft(final DraftEntity value, final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __insertionAdapterOfDraftEntity.insert(value);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object addPatch(final PatchEntity value, final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __insertionAdapterOfPatchEntity.insert(value);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object saveGuide(final GuideState value, final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __insertionAdapterOfGuideState.insert(value);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object change(final ActivityEntity value,
      final Continuation<? super Integer> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Integer>() {
      @Override
      @NonNull
      public Integer call() throws Exception {
        int _total = 0;
        __db.beginTransaction();
        try {
          _total += __updateAdapterOfActivityEntity.handle(value);
          __db.setTransactionSuccessful();
          return _total;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object delete(final String id, final Continuation<? super Integer> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Integer>() {
      @Override
      @NonNull
      public Integer call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfDelete.acquire();
        int _argIndex = 1;
        _stmt.bindString(_argIndex, id);
        try {
          __db.beginTransaction();
          try {
            final Integer _result = _stmt.executeUpdateDelete();
            __db.setTransactionSuccessful();
            return _result;
          } finally {
            __db.endTransaction();
          }
        } finally {
          __preparedStmtOfDelete.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Object deleteDraft(final String id, final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfDeleteDraft.acquire();
        int _argIndex = 1;
        _stmt.bindString(_argIndex, id);
        try {
          __db.beginTransaction();
          try {
            _stmt.executeUpdateDelete();
            __db.setTransactionSuccessful();
            return Unit.INSTANCE;
          } finally {
            __db.endTransaction();
          }
        } finally {
          __preparedStmtOfDeleteDraft.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Object deleteRelated(final String id, final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfDeleteRelated.acquire();
        int _argIndex = 1;
        _stmt.bindString(_argIndex, id);
        try {
          __db.beginTransaction();
          try {
            _stmt.executeUpdateDelete();
            __db.setTransactionSuccessful();
            return Unit.INSTANCE;
          } finally {
            __db.endTransaction();
          }
        } finally {
          __preparedStmtOfDeleteRelated.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Object get(final String id, final Continuation<? super ActivityEntity> $completion) {
    final String _sql = "SELECT * FROM activities WHERE id=?";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindString(_argIndex, id);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<ActivityEntity>() {
      @Override
      @Nullable
      public ActivityEntity call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfTitle = CursorUtil.getColumnIndexOrThrow(_cursor, "title");
          final int _cursorIndexOfTime = CursorUtil.getColumnIndexOrThrow(_cursor, "time");
          final int _cursorIndexOfTimeStart = CursorUtil.getColumnIndexOrThrow(_cursor, "time_start");
          final int _cursorIndexOfTimeEnd = CursorUtil.getColumnIndexOrThrow(_cursor, "time_end");
          final int _cursorIndexOfPlace = CursorUtil.getColumnIndexOrThrow(_cursor, "place");
          final int _cursorIndexOfPeople = CursorUtil.getColumnIndexOrThrow(_cursor, "people");
          final int _cursorIndexOfAboutMe = CursorUtil.getColumnIndexOrThrow(_cursor, "about_me");
          final int _cursorIndexOfSourceText = CursorUtil.getColumnIndexOrThrow(_cursor, "source_text");
          final int _cursorIndexOfSourceHash = CursorUtil.getColumnIndexOrThrow(_cursor, "source_hash");
          final int _cursorIndexOfStatus = CursorUtil.getColumnIndexOrThrow(_cursor, "status");
          final int _cursorIndexOfCreatedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "created_at");
          final int _cursorIndexOfUpdatedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "updated_at");
          final int _cursorIndexOfRevision = CursorUtil.getColumnIndexOrThrow(_cursor, "revision");
          final int _cursorIndexOfReminderMinutes = CursorUtil.getColumnIndexOrThrow(_cursor, "reminder_minutes");
          final int _cursorIndexOfAnswersJson = CursorUtil.getColumnIndexOrThrow(_cursor, "answers_json");
          final int _cursorIndexOfOrigin = CursorUtil.getColumnIndexOrThrow(_cursor, "origin");
          final int _cursorIndexOfAdjustedJson = CursorUtil.getColumnIndexOrThrow(_cursor, "adjusted_json");
          final ActivityEntity _result;
          if (_cursor.moveToFirst()) {
            final String _tmpId;
            _tmpId = _cursor.getString(_cursorIndexOfId);
            final String _tmpTitle;
            _tmpTitle = _cursor.getString(_cursorIndexOfTitle);
            final String _tmpTime;
            _tmpTime = _cursor.getString(_cursorIndexOfTime);
            final String _tmpTime_start;
            if (_cursor.isNull(_cursorIndexOfTimeStart)) {
              _tmpTime_start = null;
            } else {
              _tmpTime_start = _cursor.getString(_cursorIndexOfTimeStart);
            }
            final String _tmpTime_end;
            if (_cursor.isNull(_cursorIndexOfTimeEnd)) {
              _tmpTime_end = null;
            } else {
              _tmpTime_end = _cursor.getString(_cursorIndexOfTimeEnd);
            }
            final String _tmpPlace;
            _tmpPlace = _cursor.getString(_cursorIndexOfPlace);
            final String _tmpPeople;
            _tmpPeople = _cursor.getString(_cursorIndexOfPeople);
            final boolean _tmpAbout_me;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfAboutMe);
            _tmpAbout_me = _tmp != 0;
            final String _tmpSource_text;
            _tmpSource_text = _cursor.getString(_cursorIndexOfSourceText);
            final String _tmpSource_hash;
            _tmpSource_hash = _cursor.getString(_cursorIndexOfSourceHash);
            final String _tmpStatus;
            _tmpStatus = _cursor.getString(_cursorIndexOfStatus);
            final long _tmpCreated_at;
            _tmpCreated_at = _cursor.getLong(_cursorIndexOfCreatedAt);
            final long _tmpUpdated_at;
            _tmpUpdated_at = _cursor.getLong(_cursorIndexOfUpdatedAt);
            final int _tmpRevision;
            _tmpRevision = _cursor.getInt(_cursorIndexOfRevision);
            final int _tmpReminder_minutes;
            _tmpReminder_minutes = _cursor.getInt(_cursorIndexOfReminderMinutes);
            final String _tmpAnswers_json;
            _tmpAnswers_json = _cursor.getString(_cursorIndexOfAnswersJson);
            final String _tmpOrigin;
            _tmpOrigin = _cursor.getString(_cursorIndexOfOrigin);
            final String _tmpAdjusted_json;
            _tmpAdjusted_json = _cursor.getString(_cursorIndexOfAdjustedJson);
            _result = new ActivityEntity(_tmpId,_tmpTitle,_tmpTime,_tmpTime_start,_tmpTime_end,_tmpPlace,_tmpPeople,_tmpAbout_me,_tmpSource_text,_tmpSource_hash,_tmpStatus,_tmpCreated_at,_tmpUpdated_at,_tmpRevision,_tmpReminder_minutes,_tmpAnswers_json,_tmpOrigin,_tmpAdjusted_json);
          } else {
            _result = null;
          }
          return _result;
        } finally {
          _cursor.close();
          _statement.release();
        }
      }
    }, $completion);
  }

  @Override
  public Flow<List<ActivityEntity>> observe() {
    final String _sql = "SELECT * FROM activities ORDER BY time,time_start,id";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"activities"}, new Callable<List<ActivityEntity>>() {
      @Override
      @NonNull
      public List<ActivityEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfTitle = CursorUtil.getColumnIndexOrThrow(_cursor, "title");
          final int _cursorIndexOfTime = CursorUtil.getColumnIndexOrThrow(_cursor, "time");
          final int _cursorIndexOfTimeStart = CursorUtil.getColumnIndexOrThrow(_cursor, "time_start");
          final int _cursorIndexOfTimeEnd = CursorUtil.getColumnIndexOrThrow(_cursor, "time_end");
          final int _cursorIndexOfPlace = CursorUtil.getColumnIndexOrThrow(_cursor, "place");
          final int _cursorIndexOfPeople = CursorUtil.getColumnIndexOrThrow(_cursor, "people");
          final int _cursorIndexOfAboutMe = CursorUtil.getColumnIndexOrThrow(_cursor, "about_me");
          final int _cursorIndexOfSourceText = CursorUtil.getColumnIndexOrThrow(_cursor, "source_text");
          final int _cursorIndexOfSourceHash = CursorUtil.getColumnIndexOrThrow(_cursor, "source_hash");
          final int _cursorIndexOfStatus = CursorUtil.getColumnIndexOrThrow(_cursor, "status");
          final int _cursorIndexOfCreatedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "created_at");
          final int _cursorIndexOfUpdatedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "updated_at");
          final int _cursorIndexOfRevision = CursorUtil.getColumnIndexOrThrow(_cursor, "revision");
          final int _cursorIndexOfReminderMinutes = CursorUtil.getColumnIndexOrThrow(_cursor, "reminder_minutes");
          final int _cursorIndexOfAnswersJson = CursorUtil.getColumnIndexOrThrow(_cursor, "answers_json");
          final int _cursorIndexOfOrigin = CursorUtil.getColumnIndexOrThrow(_cursor, "origin");
          final int _cursorIndexOfAdjustedJson = CursorUtil.getColumnIndexOrThrow(_cursor, "adjusted_json");
          final List<ActivityEntity> _result = new ArrayList<ActivityEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final ActivityEntity _item;
            final String _tmpId;
            _tmpId = _cursor.getString(_cursorIndexOfId);
            final String _tmpTitle;
            _tmpTitle = _cursor.getString(_cursorIndexOfTitle);
            final String _tmpTime;
            _tmpTime = _cursor.getString(_cursorIndexOfTime);
            final String _tmpTime_start;
            if (_cursor.isNull(_cursorIndexOfTimeStart)) {
              _tmpTime_start = null;
            } else {
              _tmpTime_start = _cursor.getString(_cursorIndexOfTimeStart);
            }
            final String _tmpTime_end;
            if (_cursor.isNull(_cursorIndexOfTimeEnd)) {
              _tmpTime_end = null;
            } else {
              _tmpTime_end = _cursor.getString(_cursorIndexOfTimeEnd);
            }
            final String _tmpPlace;
            _tmpPlace = _cursor.getString(_cursorIndexOfPlace);
            final String _tmpPeople;
            _tmpPeople = _cursor.getString(_cursorIndexOfPeople);
            final boolean _tmpAbout_me;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfAboutMe);
            _tmpAbout_me = _tmp != 0;
            final String _tmpSource_text;
            _tmpSource_text = _cursor.getString(_cursorIndexOfSourceText);
            final String _tmpSource_hash;
            _tmpSource_hash = _cursor.getString(_cursorIndexOfSourceHash);
            final String _tmpStatus;
            _tmpStatus = _cursor.getString(_cursorIndexOfStatus);
            final long _tmpCreated_at;
            _tmpCreated_at = _cursor.getLong(_cursorIndexOfCreatedAt);
            final long _tmpUpdated_at;
            _tmpUpdated_at = _cursor.getLong(_cursorIndexOfUpdatedAt);
            final int _tmpRevision;
            _tmpRevision = _cursor.getInt(_cursorIndexOfRevision);
            final int _tmpReminder_minutes;
            _tmpReminder_minutes = _cursor.getInt(_cursorIndexOfReminderMinutes);
            final String _tmpAnswers_json;
            _tmpAnswers_json = _cursor.getString(_cursorIndexOfAnswersJson);
            final String _tmpOrigin;
            _tmpOrigin = _cursor.getString(_cursorIndexOfOrigin);
            final String _tmpAdjusted_json;
            _tmpAdjusted_json = _cursor.getString(_cursorIndexOfAdjustedJson);
            _item = new ActivityEntity(_tmpId,_tmpTitle,_tmpTime,_tmpTime_start,_tmpTime_end,_tmpPlace,_tmpPeople,_tmpAbout_me,_tmpSource_text,_tmpSource_hash,_tmpStatus,_tmpCreated_at,_tmpUpdated_at,_tmpRevision,_tmpReminder_minutes,_tmpAnswers_json,_tmpOrigin,_tmpAdjusted_json);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @Override
  public Object all(final Continuation<? super List<ActivityEntity>> $completion) {
    final String _sql = "SELECT * FROM activities";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<List<ActivityEntity>>() {
      @Override
      @NonNull
      public List<ActivityEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfTitle = CursorUtil.getColumnIndexOrThrow(_cursor, "title");
          final int _cursorIndexOfTime = CursorUtil.getColumnIndexOrThrow(_cursor, "time");
          final int _cursorIndexOfTimeStart = CursorUtil.getColumnIndexOrThrow(_cursor, "time_start");
          final int _cursorIndexOfTimeEnd = CursorUtil.getColumnIndexOrThrow(_cursor, "time_end");
          final int _cursorIndexOfPlace = CursorUtil.getColumnIndexOrThrow(_cursor, "place");
          final int _cursorIndexOfPeople = CursorUtil.getColumnIndexOrThrow(_cursor, "people");
          final int _cursorIndexOfAboutMe = CursorUtil.getColumnIndexOrThrow(_cursor, "about_me");
          final int _cursorIndexOfSourceText = CursorUtil.getColumnIndexOrThrow(_cursor, "source_text");
          final int _cursorIndexOfSourceHash = CursorUtil.getColumnIndexOrThrow(_cursor, "source_hash");
          final int _cursorIndexOfStatus = CursorUtil.getColumnIndexOrThrow(_cursor, "status");
          final int _cursorIndexOfCreatedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "created_at");
          final int _cursorIndexOfUpdatedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "updated_at");
          final int _cursorIndexOfRevision = CursorUtil.getColumnIndexOrThrow(_cursor, "revision");
          final int _cursorIndexOfReminderMinutes = CursorUtil.getColumnIndexOrThrow(_cursor, "reminder_minutes");
          final int _cursorIndexOfAnswersJson = CursorUtil.getColumnIndexOrThrow(_cursor, "answers_json");
          final int _cursorIndexOfOrigin = CursorUtil.getColumnIndexOrThrow(_cursor, "origin");
          final int _cursorIndexOfAdjustedJson = CursorUtil.getColumnIndexOrThrow(_cursor, "adjusted_json");
          final List<ActivityEntity> _result = new ArrayList<ActivityEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final ActivityEntity _item;
            final String _tmpId;
            _tmpId = _cursor.getString(_cursorIndexOfId);
            final String _tmpTitle;
            _tmpTitle = _cursor.getString(_cursorIndexOfTitle);
            final String _tmpTime;
            _tmpTime = _cursor.getString(_cursorIndexOfTime);
            final String _tmpTime_start;
            if (_cursor.isNull(_cursorIndexOfTimeStart)) {
              _tmpTime_start = null;
            } else {
              _tmpTime_start = _cursor.getString(_cursorIndexOfTimeStart);
            }
            final String _tmpTime_end;
            if (_cursor.isNull(_cursorIndexOfTimeEnd)) {
              _tmpTime_end = null;
            } else {
              _tmpTime_end = _cursor.getString(_cursorIndexOfTimeEnd);
            }
            final String _tmpPlace;
            _tmpPlace = _cursor.getString(_cursorIndexOfPlace);
            final String _tmpPeople;
            _tmpPeople = _cursor.getString(_cursorIndexOfPeople);
            final boolean _tmpAbout_me;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfAboutMe);
            _tmpAbout_me = _tmp != 0;
            final String _tmpSource_text;
            _tmpSource_text = _cursor.getString(_cursorIndexOfSourceText);
            final String _tmpSource_hash;
            _tmpSource_hash = _cursor.getString(_cursorIndexOfSourceHash);
            final String _tmpStatus;
            _tmpStatus = _cursor.getString(_cursorIndexOfStatus);
            final long _tmpCreated_at;
            _tmpCreated_at = _cursor.getLong(_cursorIndexOfCreatedAt);
            final long _tmpUpdated_at;
            _tmpUpdated_at = _cursor.getLong(_cursorIndexOfUpdatedAt);
            final int _tmpRevision;
            _tmpRevision = _cursor.getInt(_cursorIndexOfRevision);
            final int _tmpReminder_minutes;
            _tmpReminder_minutes = _cursor.getInt(_cursorIndexOfReminderMinutes);
            final String _tmpAnswers_json;
            _tmpAnswers_json = _cursor.getString(_cursorIndexOfAnswersJson);
            final String _tmpOrigin;
            _tmpOrigin = _cursor.getString(_cursorIndexOfOrigin);
            final String _tmpAdjusted_json;
            _tmpAdjusted_json = _cursor.getString(_cursorIndexOfAdjustedJson);
            _item = new ActivityEntity(_tmpId,_tmpTitle,_tmpTime,_tmpTime_start,_tmpTime_end,_tmpPlace,_tmpPeople,_tmpAbout_me,_tmpSource_text,_tmpSource_hash,_tmpStatus,_tmpCreated_at,_tmpUpdated_at,_tmpRevision,_tmpReminder_minutes,_tmpAnswers_json,_tmpOrigin,_tmpAdjusted_json);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
          _statement.release();
        }
      }
    }, $completion);
  }

  @Override
  public Flow<List<DraftEntity>> drafts() {
    final String _sql = "SELECT * FROM drafts ORDER BY updated_at DESC";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"drafts"}, new Callable<List<DraftEntity>>() {
      @Override
      @NonNull
      public List<DraftEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfActivityId = CursorUtil.getColumnIndexOrThrow(_cursor, "activity_id");
          final int _cursorIndexOfContent = CursorUtil.getColumnIndexOrThrow(_cursor, "content");
          final int _cursorIndexOfUpdatedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "updated_at");
          final List<DraftEntity> _result = new ArrayList<DraftEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final DraftEntity _item;
            final String _tmpId;
            _tmpId = _cursor.getString(_cursorIndexOfId);
            final String _tmpActivity_id;
            if (_cursor.isNull(_cursorIndexOfActivityId)) {
              _tmpActivity_id = null;
            } else {
              _tmpActivity_id = _cursor.getString(_cursorIndexOfActivityId);
            }
            final String _tmpContent;
            _tmpContent = _cursor.getString(_cursorIndexOfContent);
            final long _tmpUpdated_at;
            _tmpUpdated_at = _cursor.getLong(_cursorIndexOfUpdatedAt);
            _item = new DraftEntity(_tmpId,_tmpActivity_id,_tmpContent,_tmpUpdated_at);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @Override
  public Object draft(final String id, final Continuation<? super DraftEntity> $completion) {
    final String _sql = "SELECT * FROM drafts WHERE id=?";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindString(_argIndex, id);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<DraftEntity>() {
      @Override
      @Nullable
      public DraftEntity call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfActivityId = CursorUtil.getColumnIndexOrThrow(_cursor, "activity_id");
          final int _cursorIndexOfContent = CursorUtil.getColumnIndexOrThrow(_cursor, "content");
          final int _cursorIndexOfUpdatedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "updated_at");
          final DraftEntity _result;
          if (_cursor.moveToFirst()) {
            final String _tmpId;
            _tmpId = _cursor.getString(_cursorIndexOfId);
            final String _tmpActivity_id;
            if (_cursor.isNull(_cursorIndexOfActivityId)) {
              _tmpActivity_id = null;
            } else {
              _tmpActivity_id = _cursor.getString(_cursorIndexOfActivityId);
            }
            final String _tmpContent;
            _tmpContent = _cursor.getString(_cursorIndexOfContent);
            final long _tmpUpdated_at;
            _tmpUpdated_at = _cursor.getLong(_cursorIndexOfUpdatedAt);
            _result = new DraftEntity(_tmpId,_tmpActivity_id,_tmpContent,_tmpUpdated_at);
          } else {
            _result = null;
          }
          return _result;
        } finally {
          _cursor.close();
          _statement.release();
        }
      }
    }, $completion);
  }

  @Override
  public Flow<List<PatchEntity>> history(final String id) {
    final String _sql = "SELECT * FROM patches WHERE activity_id=? ORDER BY revision DESC";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindString(_argIndex, id);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"patches"}, new Callable<List<PatchEntity>>() {
      @Override
      @NonNull
      public List<PatchEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfActivityId = CursorUtil.getColumnIndexOrThrow(_cursor, "activity_id");
          final int _cursorIndexOfSupplementText = CursorUtil.getColumnIndexOrThrow(_cursor, "supplement_text");
          final int _cursorIndexOfChangesJson = CursorUtil.getColumnIndexOrThrow(_cursor, "changes_json");
          final int _cursorIndexOfProcessedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "processed_at");
          final int _cursorIndexOfRevision = CursorUtil.getColumnIndexOrThrow(_cursor, "revision");
          final int _cursorIndexOfKind = CursorUtil.getColumnIndexOrThrow(_cursor, "kind");
          final int _cursorIndexOfReversesId = CursorUtil.getColumnIndexOrThrow(_cursor, "reverses_id");
          final int _cursorIndexOfAnswersJson = CursorUtil.getColumnIndexOrThrow(_cursor, "answers_json");
          final List<PatchEntity> _result = new ArrayList<PatchEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final PatchEntity _item;
            final String _tmpId;
            _tmpId = _cursor.getString(_cursorIndexOfId);
            final String _tmpActivity_id;
            _tmpActivity_id = _cursor.getString(_cursorIndexOfActivityId);
            final String _tmpSupplement_text;
            _tmpSupplement_text = _cursor.getString(_cursorIndexOfSupplementText);
            final String _tmpChanges_json;
            _tmpChanges_json = _cursor.getString(_cursorIndexOfChangesJson);
            final long _tmpProcessed_at;
            _tmpProcessed_at = _cursor.getLong(_cursorIndexOfProcessedAt);
            final int _tmpRevision;
            _tmpRevision = _cursor.getInt(_cursorIndexOfRevision);
            final String _tmpKind;
            _tmpKind = _cursor.getString(_cursorIndexOfKind);
            final String _tmpReverses_id;
            if (_cursor.isNull(_cursorIndexOfReversesId)) {
              _tmpReverses_id = null;
            } else {
              _tmpReverses_id = _cursor.getString(_cursorIndexOfReversesId);
            }
            final String _tmpAnswers_json;
            _tmpAnswers_json = _cursor.getString(_cursorIndexOfAnswersJson);
            _item = new PatchEntity(_tmpId,_tmpActivity_id,_tmpSupplement_text,_tmpChanges_json,_tmpProcessed_at,_tmpRevision,_tmpKind,_tmpReverses_id,_tmpAnswers_json);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @Override
  public Object versions(final String id,
      final Continuation<? super List<PatchEntity>> $completion) {
    final String _sql = "SELECT * FROM patches WHERE activity_id=? ORDER BY revision DESC";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindString(_argIndex, id);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<List<PatchEntity>>() {
      @Override
      @NonNull
      public List<PatchEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfActivityId = CursorUtil.getColumnIndexOrThrow(_cursor, "activity_id");
          final int _cursorIndexOfSupplementText = CursorUtil.getColumnIndexOrThrow(_cursor, "supplement_text");
          final int _cursorIndexOfChangesJson = CursorUtil.getColumnIndexOrThrow(_cursor, "changes_json");
          final int _cursorIndexOfProcessedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "processed_at");
          final int _cursorIndexOfRevision = CursorUtil.getColumnIndexOrThrow(_cursor, "revision");
          final int _cursorIndexOfKind = CursorUtil.getColumnIndexOrThrow(_cursor, "kind");
          final int _cursorIndexOfReversesId = CursorUtil.getColumnIndexOrThrow(_cursor, "reverses_id");
          final int _cursorIndexOfAnswersJson = CursorUtil.getColumnIndexOrThrow(_cursor, "answers_json");
          final List<PatchEntity> _result = new ArrayList<PatchEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final PatchEntity _item;
            final String _tmpId;
            _tmpId = _cursor.getString(_cursorIndexOfId);
            final String _tmpActivity_id;
            _tmpActivity_id = _cursor.getString(_cursorIndexOfActivityId);
            final String _tmpSupplement_text;
            _tmpSupplement_text = _cursor.getString(_cursorIndexOfSupplementText);
            final String _tmpChanges_json;
            _tmpChanges_json = _cursor.getString(_cursorIndexOfChangesJson);
            final long _tmpProcessed_at;
            _tmpProcessed_at = _cursor.getLong(_cursorIndexOfProcessedAt);
            final int _tmpRevision;
            _tmpRevision = _cursor.getInt(_cursorIndexOfRevision);
            final String _tmpKind;
            _tmpKind = _cursor.getString(_cursorIndexOfKind);
            final String _tmpReverses_id;
            if (_cursor.isNull(_cursorIndexOfReversesId)) {
              _tmpReverses_id = null;
            } else {
              _tmpReverses_id = _cursor.getString(_cursorIndexOfReversesId);
            }
            final String _tmpAnswers_json;
            _tmpAnswers_json = _cursor.getString(_cursorIndexOfAnswersJson);
            _item = new PatchEntity(_tmpId,_tmpActivity_id,_tmpSupplement_text,_tmpChanges_json,_tmpProcessed_at,_tmpRevision,_tmpKind,_tmpReverses_id,_tmpAnswers_json);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
          _statement.release();
        }
      }
    }, $completion);
  }

  @Override
  public Flow<GuideState> observeGuide() {
    final String _sql = "SELECT * FROM guide_state WHERE id=1";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"guide_state"}, new Callable<GuideState>() {
      @Override
      @Nullable
      public GuideState call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfBaseDone = CursorUtil.getColumnIndexOrThrow(_cursor, "baseDone");
          final int _cursorIndexOfSupplementDone = CursorUtil.getColumnIndexOrThrow(_cursor, "supplementDone");
          final int _cursorIndexOfQuestionDone = CursorUtil.getColumnIndexOrThrow(_cursor, "questionDone");
          final int _cursorIndexOfPendingActivityId = CursorUtil.getColumnIndexOrThrow(_cursor, "pendingActivityId");
          final GuideState _result;
          if (_cursor.moveToFirst()) {
            final int _tmpId;
            _tmpId = _cursor.getInt(_cursorIndexOfId);
            final boolean _tmpBaseDone;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfBaseDone);
            _tmpBaseDone = _tmp != 0;
            final boolean _tmpSupplementDone;
            final int _tmp_1;
            _tmp_1 = _cursor.getInt(_cursorIndexOfSupplementDone);
            _tmpSupplementDone = _tmp_1 != 0;
            final boolean _tmpQuestionDone;
            final int _tmp_2;
            _tmp_2 = _cursor.getInt(_cursorIndexOfQuestionDone);
            _tmpQuestionDone = _tmp_2 != 0;
            final String _tmpPendingActivityId;
            if (_cursor.isNull(_cursorIndexOfPendingActivityId)) {
              _tmpPendingActivityId = null;
            } else {
              _tmpPendingActivityId = _cursor.getString(_cursorIndexOfPendingActivityId);
            }
            _result = new GuideState(_tmpId,_tmpBaseDone,_tmpSupplementDone,_tmpQuestionDone,_tmpPendingActivityId);
          } else {
            _result = null;
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @Override
  public Object guide(final Continuation<? super GuideState> $completion) {
    final String _sql = "SELECT * FROM guide_state WHERE id=1";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<GuideState>() {
      @Override
      @Nullable
      public GuideState call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfBaseDone = CursorUtil.getColumnIndexOrThrow(_cursor, "baseDone");
          final int _cursorIndexOfSupplementDone = CursorUtil.getColumnIndexOrThrow(_cursor, "supplementDone");
          final int _cursorIndexOfQuestionDone = CursorUtil.getColumnIndexOrThrow(_cursor, "questionDone");
          final int _cursorIndexOfPendingActivityId = CursorUtil.getColumnIndexOrThrow(_cursor, "pendingActivityId");
          final GuideState _result;
          if (_cursor.moveToFirst()) {
            final int _tmpId;
            _tmpId = _cursor.getInt(_cursorIndexOfId);
            final boolean _tmpBaseDone;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfBaseDone);
            _tmpBaseDone = _tmp != 0;
            final boolean _tmpSupplementDone;
            final int _tmp_1;
            _tmp_1 = _cursor.getInt(_cursorIndexOfSupplementDone);
            _tmpSupplementDone = _tmp_1 != 0;
            final boolean _tmpQuestionDone;
            final int _tmp_2;
            _tmp_2 = _cursor.getInt(_cursorIndexOfQuestionDone);
            _tmpQuestionDone = _tmp_2 != 0;
            final String _tmpPendingActivityId;
            if (_cursor.isNull(_cursorIndexOfPendingActivityId)) {
              _tmpPendingActivityId = null;
            } else {
              _tmpPendingActivityId = _cursor.getString(_cursorIndexOfPendingActivityId);
            }
            _result = new GuideState(_tmpId,_tmpBaseDone,_tmpSupplementDone,_tmpQuestionDone,_tmpPendingActivityId);
          } else {
            _result = null;
          }
          return _result;
        } finally {
          _cursor.close();
          _statement.release();
        }
      }
    }, $completion);
  }

  @NonNull
  public static List<Class<?>> getRequiredConverters() {
    return Collections.emptyList();
  }
}
