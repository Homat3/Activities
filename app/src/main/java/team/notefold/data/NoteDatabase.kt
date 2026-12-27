package team.notefold.data

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName="activities")
data class ActivityEntity(
    @PrimaryKey val id:String, val title:String, val time:String,
    val time_start:String?, val time_end:String?, val place:String, val people:String,
    val about_me:Boolean, val source_text:String, val source_hash:String, val status:String,
    val created_at:Long, val updated_at:Long,
    @ColumnInfo(defaultValue="1") val revision:Int=1,
    @ColumnInfo(defaultValue="-1") val reminder_minutes:Int=-1,
    @ColumnInfo(defaultValue="'[]'") val answers_json:String="[]",
    @ColumnInfo(defaultValue="'手动'") val origin:String="手动",
    @ColumnInfo(defaultValue="'[]'") val adjusted_json:String="[]"
)
@Entity(tableName="drafts")
data class DraftEntity(@PrimaryKey val id:String, val activity_id:String?, val content:String, val updated_at:Long)

@Entity(tableName="guide_state")
data class GuideState(
    @PrimaryKey val id:Int=1,
    val baseDone:Boolean=false,
    val supplementDone:Boolean=false,
    val questionDone:Boolean=false,
    val pendingActivityId:String?=null
)

@Entity(tableName="patches",foreignKeys=[ForeignKey(entity=ActivityEntity::class,
    parentColumns=["id"],childColumns=["activity_id"],onDelete=ForeignKey.CASCADE)],
    indices=[Index(value=["activity_id","revision"],unique=true)])
data class PatchEntity(
    @PrimaryKey val id:String, val activity_id:String, val supplement_text:String,
    val changes_json:String, val processed_at:Long, val revision:Int,
    val kind:String, val reverses_id:String?, val answers_json:String
)

@Dao
interface ActivityDao {
    @Insert(onConflict=OnConflictStrategy.ABORT) suspend fun create(value:ActivityEntity)
    @Update suspend fun change(value:ActivityEntity):Int
    @Query("SELECT * FROM activities WHERE id=:id") suspend fun get(id:String):ActivityEntity?
    @Query("SELECT * FROM activities ORDER BY time,time_start,id") fun observe():Flow<List<ActivityEntity>>
    @Query("SELECT * FROM activities") suspend fun all():List<ActivityEntity>
    @Query("DELETE FROM activities WHERE id=:id") suspend fun delete(id:String):Int
    @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun saveDraft(value:DraftEntity)
    @Query("SELECT * FROM drafts ORDER BY updated_at DESC") fun drafts():Flow<List<DraftEntity>>
    @Query("SELECT * FROM drafts WHERE id=:id") suspend fun draft(id:String):DraftEntity?
    @Query("DELETE FROM drafts WHERE id=:id") suspend fun deleteDraft(id:String)
    @Insert(onConflict=OnConflictStrategy.ABORT) suspend fun addPatch(value:PatchEntity)
    @Query("SELECT * FROM patches WHERE activity_id=:id ORDER BY revision DESC") fun history(id:String):Flow<List<PatchEntity>>
    @Query("SELECT * FROM patches WHERE activity_id=:id ORDER BY revision DESC") suspend fun versions(id:String):List<PatchEntity>
    @Query("DELETE FROM drafts WHERE activity_id=:id") suspend fun deleteRelated(id:String)
    @Query("SELECT * FROM guide_state WHERE id=1") fun observeGuide():Flow<GuideState?>
    @Query("SELECT * FROM guide_state WHERE id=1") suspend fun guide():GuideState?
    @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun saveGuide(value:GuideState)
}

@Database(entities=[ActivityEntity::class,DraftEntity::class,PatchEntity::class,GuideState::class],version=3,exportSchema=true)
abstract class NoteDatabase:RoomDatabase(){
    abstract fun activities():ActivityDao
    companion object {
        fun open(ctx:Context)=Room.databaseBuilder(ctx.applicationContext,NoteDatabase::class.java,"notefold.db")
            .addMigrations(MIGRATION_1_2,MIGRATION_2_3).build()

        val MIGRATION_2_3 = object : Migration(2,3) {
            override fun migrate(db:SupportSQLiteDatabase) {
                db.execSQL("""CREATE TABLE IF NOT EXISTS guide_state (
                    id INTEGER NOT NULL PRIMARY KEY, baseDone INTEGER NOT NULL,
                    supplementDone INTEGER NOT NULL, questionDone INTEGER NOT NULL, pendingActivityId TEXT)""")
            }
        }

        val MIGRATION_1_2 = object : Migration(1,2) {
            override fun migrate(db:SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE activities ADD COLUMN revision INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE activities ADD COLUMN reminder_minutes INTEGER NOT NULL DEFAULT -1")
                db.execSQL("ALTER TABLE activities ADD COLUMN answers_json TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE activities ADD COLUMN origin TEXT NOT NULL DEFAULT '手动'")
                db.execSQL("ALTER TABLE activities ADD COLUMN adjusted_json TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("""CREATE TABLE IF NOT EXISTS patches (
                    id TEXT NOT NULL PRIMARY KEY, activity_id TEXT NOT NULL, supplement_text TEXT NOT NULL,
                    changes_json TEXT NOT NULL, processed_at INTEGER NOT NULL, revision INTEGER NOT NULL,
                    kind TEXT NOT NULL, reverses_id TEXT, answers_json TEXT NOT NULL,
                    FOREIGN KEY(activity_id) REFERENCES activities(id) ON UPDATE NO ACTION ON DELETE CASCADE)""")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_patches_activity_id_revision ON patches(activity_id, revision)")
            }
        }
    }
}
