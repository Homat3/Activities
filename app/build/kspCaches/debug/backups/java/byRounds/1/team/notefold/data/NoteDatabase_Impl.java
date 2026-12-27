package team.notefold.data;

import androidx.annotation.NonNull;
import androidx.room.DatabaseConfiguration;
import androidx.room.InvalidationTracker;
import androidx.room.RoomDatabase;
import androidx.room.RoomOpenHelper;
import androidx.room.migration.AutoMigrationSpec;
import androidx.room.migration.Migration;
import androidx.room.util.DBUtil;
import androidx.room.util.TableInfo;
import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.sqlite.db.SupportSQLiteOpenHelper;
import java.lang.Class;
import java.lang.Override;
import java.lang.String;
import java.lang.SuppressWarnings;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.processing.Generated;

@Generated("androidx.room.RoomProcessor")
@SuppressWarnings({"unchecked", "deprecation"})
public final class NoteDatabase_Impl extends NoteDatabase {
  private volatile ActivityDao _activityDao;

  @Override
  @NonNull
  protected SupportSQLiteOpenHelper createOpenHelper(@NonNull final DatabaseConfiguration config) {
    final SupportSQLiteOpenHelper.Callback _openCallback = new RoomOpenHelper(config, new RoomOpenHelper.Delegate(3) {
      @Override
      public void createAllTables(@NonNull final SupportSQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `activities` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `time` TEXT NOT NULL, `time_start` TEXT, `time_end` TEXT, `place` TEXT NOT NULL, `people` TEXT NOT NULL, `about_me` INTEGER NOT NULL, `source_text` TEXT NOT NULL, `source_hash` TEXT NOT NULL, `status` TEXT NOT NULL, `created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, `revision` INTEGER NOT NULL DEFAULT 1, `reminder_minutes` INTEGER NOT NULL DEFAULT -1, `answers_json` TEXT NOT NULL DEFAULT '[]', `origin` TEXT NOT NULL DEFAULT '手动', `adjusted_json` TEXT NOT NULL DEFAULT '[]', PRIMARY KEY(`id`))");
        db.execSQL("CREATE TABLE IF NOT EXISTS `drafts` (`id` TEXT NOT NULL, `activity_id` TEXT, `content` TEXT NOT NULL, `updated_at` INTEGER NOT NULL, PRIMARY KEY(`id`))");
        db.execSQL("CREATE TABLE IF NOT EXISTS `patches` (`id` TEXT NOT NULL, `activity_id` TEXT NOT NULL, `supplement_text` TEXT NOT NULL, `changes_json` TEXT NOT NULL, `processed_at` INTEGER NOT NULL, `revision` INTEGER NOT NULL, `kind` TEXT NOT NULL, `reverses_id` TEXT, `answers_json` TEXT NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`activity_id`) REFERENCES `activities`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )");
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_patches_activity_id_revision` ON `patches` (`activity_id`, `revision`)");
        db.execSQL("CREATE TABLE IF NOT EXISTS `guide_state` (`id` INTEGER NOT NULL, `baseDone` INTEGER NOT NULL, `supplementDone` INTEGER NOT NULL, `questionDone` INTEGER NOT NULL, `pendingActivityId` TEXT, PRIMARY KEY(`id`))");
        db.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)");
        db.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, 'a974430d6e6057e951f709edb2cff4be')");
      }

      @Override
      public void dropAllTables(@NonNull final SupportSQLiteDatabase db) {
        db.execSQL("DROP TABLE IF EXISTS `activities`");
        db.execSQL("DROP TABLE IF EXISTS `drafts`");
        db.execSQL("DROP TABLE IF EXISTS `patches`");
        db.execSQL("DROP TABLE IF EXISTS `guide_state`");
        final List<? extends RoomDatabase.Callback> _callbacks = mCallbacks;
        if (_callbacks != null) {
          for (RoomDatabase.Callback _callback : _callbacks) {
            _callback.onDestructiveMigration(db);
          }
        }
      }

      @Override
      public void onCreate(@NonNull final SupportSQLiteDatabase db) {
        final List<? extends RoomDatabase.Callback> _callbacks = mCallbacks;
        if (_callbacks != null) {
          for (RoomDatabase.Callback _callback : _callbacks) {
            _callback.onCreate(db);
          }
        }
      }

      @Override
      public void onOpen(@NonNull final SupportSQLiteDatabase db) {
        mDatabase = db;
        db.execSQL("PRAGMA foreign_keys = ON");
        internalInitInvalidationTracker(db);
        final List<? extends RoomDatabase.Callback> _callbacks = mCallbacks;
        if (_callbacks != null) {
          for (RoomDatabase.Callback _callback : _callbacks) {
            _callback.onOpen(db);
          }
        }
      }

      @Override
      public void onPreMigrate(@NonNull final SupportSQLiteDatabase db) {
        DBUtil.dropFtsSyncTriggers(db);
      }

      @Override
      public void onPostMigrate(@NonNull final SupportSQLiteDatabase db) {
      }

      @Override
      @NonNull
      public RoomOpenHelper.ValidationResult onValidateSchema(
          @NonNull final SupportSQLiteDatabase db) {
        final HashMap<String, TableInfo.Column> _columnsActivities = new HashMap<String, TableInfo.Column>(18);
        _columnsActivities.put("id", new TableInfo.Column("id", "TEXT", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsActivities.put("title", new TableInfo.Column("title", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsActivities.put("time", new TableInfo.Column("time", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsActivities.put("time_start", new TableInfo.Column("time_start", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsActivities.put("time_end", new TableInfo.Column("time_end", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsActivities.put("place", new TableInfo.Column("place", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsActivities.put("people", new TableInfo.Column("people", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsActivities.put("about_me", new TableInfo.Column("about_me", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsActivities.put("source_text", new TableInfo.Column("source_text", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsActivities.put("source_hash", new TableInfo.Column("source_hash", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsActivities.put("status", new TableInfo.Column("status", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsActivities.put("created_at", new TableInfo.Column("created_at", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsActivities.put("updated_at", new TableInfo.Column("updated_at", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsActivities.put("revision", new TableInfo.Column("revision", "INTEGER", true, 0, "1", TableInfo.CREATED_FROM_ENTITY));
        _columnsActivities.put("reminder_minutes", new TableInfo.Column("reminder_minutes", "INTEGER", true, 0, "-1", TableInfo.CREATED_FROM_ENTITY));
        _columnsActivities.put("answers_json", new TableInfo.Column("answers_json", "TEXT", true, 0, "'[]'", TableInfo.CREATED_FROM_ENTITY));
        _columnsActivities.put("origin", new TableInfo.Column("origin", "TEXT", true, 0, "'手动'", TableInfo.CREATED_FROM_ENTITY));
        _columnsActivities.put("adjusted_json", new TableInfo.Column("adjusted_json", "TEXT", true, 0, "'[]'", TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysActivities = new HashSet<TableInfo.ForeignKey>(0);
        final HashSet<TableInfo.Index> _indicesActivities = new HashSet<TableInfo.Index>(0);
        final TableInfo _infoActivities = new TableInfo("activities", _columnsActivities, _foreignKeysActivities, _indicesActivities);
        final TableInfo _existingActivities = TableInfo.read(db, "activities");
        if (!_infoActivities.equals(_existingActivities)) {
          return new RoomOpenHelper.ValidationResult(false, "activities(team.notefold.data.ActivityEntity).\n"
                  + " Expected:\n" + _infoActivities + "\n"
                  + " Found:\n" + _existingActivities);
        }
        final HashMap<String, TableInfo.Column> _columnsDrafts = new HashMap<String, TableInfo.Column>(4);
        _columnsDrafts.put("id", new TableInfo.Column("id", "TEXT", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsDrafts.put("activity_id", new TableInfo.Column("activity_id", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsDrafts.put("content", new TableInfo.Column("content", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsDrafts.put("updated_at", new TableInfo.Column("updated_at", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysDrafts = new HashSet<TableInfo.ForeignKey>(0);
        final HashSet<TableInfo.Index> _indicesDrafts = new HashSet<TableInfo.Index>(0);
        final TableInfo _infoDrafts = new TableInfo("drafts", _columnsDrafts, _foreignKeysDrafts, _indicesDrafts);
        final TableInfo _existingDrafts = TableInfo.read(db, "drafts");
        if (!_infoDrafts.equals(_existingDrafts)) {
          return new RoomOpenHelper.ValidationResult(false, "drafts(team.notefold.data.DraftEntity).\n"
                  + " Expected:\n" + _infoDrafts + "\n"
                  + " Found:\n" + _existingDrafts);
        }
        final HashMap<String, TableInfo.Column> _columnsPatches = new HashMap<String, TableInfo.Column>(9);
        _columnsPatches.put("id", new TableInfo.Column("id", "TEXT", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsPatches.put("activity_id", new TableInfo.Column("activity_id", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsPatches.put("supplement_text", new TableInfo.Column("supplement_text", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsPatches.put("changes_json", new TableInfo.Column("changes_json", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsPatches.put("processed_at", new TableInfo.Column("processed_at", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsPatches.put("revision", new TableInfo.Column("revision", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsPatches.put("kind", new TableInfo.Column("kind", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsPatches.put("reverses_id", new TableInfo.Column("reverses_id", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsPatches.put("answers_json", new TableInfo.Column("answers_json", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysPatches = new HashSet<TableInfo.ForeignKey>(1);
        _foreignKeysPatches.add(new TableInfo.ForeignKey("activities", "CASCADE", "NO ACTION", Arrays.asList("activity_id"), Arrays.asList("id")));
        final HashSet<TableInfo.Index> _indicesPatches = new HashSet<TableInfo.Index>(1);
        _indicesPatches.add(new TableInfo.Index("index_patches_activity_id_revision", true, Arrays.asList("activity_id", "revision"), Arrays.asList("ASC", "ASC")));
        final TableInfo _infoPatches = new TableInfo("patches", _columnsPatches, _foreignKeysPatches, _indicesPatches);
        final TableInfo _existingPatches = TableInfo.read(db, "patches");
        if (!_infoPatches.equals(_existingPatches)) {
          return new RoomOpenHelper.ValidationResult(false, "patches(team.notefold.data.PatchEntity).\n"
                  + " Expected:\n" + _infoPatches + "\n"
                  + " Found:\n" + _existingPatches);
        }
        final HashMap<String, TableInfo.Column> _columnsGuideState = new HashMap<String, TableInfo.Column>(5);
        _columnsGuideState.put("id", new TableInfo.Column("id", "INTEGER", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsGuideState.put("baseDone", new TableInfo.Column("baseDone", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsGuideState.put("supplementDone", new TableInfo.Column("supplementDone", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsGuideState.put("questionDone", new TableInfo.Column("questionDone", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsGuideState.put("pendingActivityId", new TableInfo.Column("pendingActivityId", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysGuideState = new HashSet<TableInfo.ForeignKey>(0);
        final HashSet<TableInfo.Index> _indicesGuideState = new HashSet<TableInfo.Index>(0);
        final TableInfo _infoGuideState = new TableInfo("guide_state", _columnsGuideState, _foreignKeysGuideState, _indicesGuideState);
        final TableInfo _existingGuideState = TableInfo.read(db, "guide_state");
        if (!_infoGuideState.equals(_existingGuideState)) {
          return new RoomOpenHelper.ValidationResult(false, "guide_state(team.notefold.data.GuideState).\n"
                  + " Expected:\n" + _infoGuideState + "\n"
                  + " Found:\n" + _existingGuideState);
        }
        return new RoomOpenHelper.ValidationResult(true, null);
      }
    }, "a974430d6e6057e951f709edb2cff4be", "b251f3af5dbb83598e02d72fd265b00a");
    final SupportSQLiteOpenHelper.Configuration _sqliteConfig = SupportSQLiteOpenHelper.Configuration.builder(config.context).name(config.name).callback(_openCallback).build();
    final SupportSQLiteOpenHelper _helper = config.sqliteOpenHelperFactory.create(_sqliteConfig);
    return _helper;
  }

  @Override
  @NonNull
  protected InvalidationTracker createInvalidationTracker() {
    final HashMap<String, String> _shadowTablesMap = new HashMap<String, String>(0);
    final HashMap<String, Set<String>> _viewTables = new HashMap<String, Set<String>>(0);
    return new InvalidationTracker(this, _shadowTablesMap, _viewTables, "activities","drafts","patches","guide_state");
  }

  @Override
  public void clearAllTables() {
    super.assertNotMainThread();
    final SupportSQLiteDatabase _db = super.getOpenHelper().getWritableDatabase();
    final boolean _supportsDeferForeignKeys = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP;
    try {
      if (!_supportsDeferForeignKeys) {
        _db.execSQL("PRAGMA foreign_keys = FALSE");
      }
      super.beginTransaction();
      if (_supportsDeferForeignKeys) {
        _db.execSQL("PRAGMA defer_foreign_keys = TRUE");
      }
      _db.execSQL("DELETE FROM `activities`");
      _db.execSQL("DELETE FROM `drafts`");
      _db.execSQL("DELETE FROM `patches`");
      _db.execSQL("DELETE FROM `guide_state`");
      super.setTransactionSuccessful();
    } finally {
      super.endTransaction();
      if (!_supportsDeferForeignKeys) {
        _db.execSQL("PRAGMA foreign_keys = TRUE");
      }
      _db.query("PRAGMA wal_checkpoint(FULL)").close();
      if (!_db.inTransaction()) {
        _db.execSQL("VACUUM");
      }
    }
  }

  @Override
  @NonNull
  protected Map<Class<?>, List<Class<?>>> getRequiredTypeConverters() {
    final HashMap<Class<?>, List<Class<?>>> _typeConvertersMap = new HashMap<Class<?>, List<Class<?>>>();
    _typeConvertersMap.put(ActivityDao.class, ActivityDao_Impl.getRequiredConverters());
    return _typeConvertersMap;
  }

  @Override
  @NonNull
  public Set<Class<? extends AutoMigrationSpec>> getRequiredAutoMigrationSpecs() {
    final HashSet<Class<? extends AutoMigrationSpec>> _autoMigrationSpecsSet = new HashSet<Class<? extends AutoMigrationSpec>>();
    return _autoMigrationSpecsSet;
  }

  @Override
  @NonNull
  public List<Migration> getAutoMigrations(
      @NonNull final Map<Class<? extends AutoMigrationSpec>, AutoMigrationSpec> autoMigrationSpecs) {
    final List<Migration> _autoMigrations = new ArrayList<Migration>();
    return _autoMigrations;
  }

  @Override
  public ActivityDao activities() {
    if (_activityDao != null) {
      return _activityDao;
    } else {
      synchronized(this) {
        if(_activityDao == null) {
          _activityDao = new ActivityDao_Impl(this);
        }
        return _activityDao;
      }
    }
  }
}
