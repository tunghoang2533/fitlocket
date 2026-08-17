package com.example.fitlocket.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.fitlocket.data.dao.FitDao
import com.example.fitlocket.data.model.*

@Database(entities = [User::class, WeightMetric::class, MediaPost::class, ChatSession::class, WorkoutSession::class, WaterEntry::class, WeightGoal::class, FastingSession::class, CalorieEntry::class, MealPreset::class, CustomWorkoutDay::class], version = 14, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun fitDao(): FitDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        // Migration 1->2: thêm cột gender vào bảng user_table
        // (dùng cho công thức BIA). Giá trị mặc định "NAM".
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_table ADD COLUMN gender TEXT NOT NULL DEFAULT 'NAM'")
            }
        }

        // Migration 2->3: đổi kiểu cột visceralFat từ INTEGER sang REAL
        // (do Entities.WeightMetric.visceralFat đổi từ Int sang Double)
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS weight_metrics_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        userId INTEGER NOT NULL,
                        weight REAL NOT NULL,
                        bmi REAL NOT NULL,
                        fatPercentage REAL NOT NULL,
                        fatMass REAL NOT NULL,
                        skeletalMusclePercentage REAL NOT NULL,
                        skeletalMuscleMass REAL NOT NULL,
                        musclePercentage REAL NOT NULL,
                        muscleMass REAL NOT NULL,
                        waterPercentage REAL NOT NULL,
                        waterMass REAL NOT NULL,
                        visceralFat REAL NOT NULL,
                        boneMass REAL NOT NULL,
                        bmr REAL NOT NULL,
                        proteinPercentage REAL NOT NULL,
                        obesityPercentage REAL NOT NULL,
                        metabolicAge INTEGER NOT NULL,
                        lbm REAL NOT NULL,
                        timestamp INTEGER NOT NULL
                    )
                """)
                db.execSQL("INSERT INTO weight_metrics_new SELECT * FROM weight_metrics")
                db.execSQL("DROP TABLE weight_metrics")
                db.execSQL("ALTER TABLE weight_metrics_new RENAME TO weight_metrics")
            }
        }

        // Migration 3->4: Thêm cột cho multi-user
        // - user_table: thêm avatar TEXT, lastWeight REAL
        // - media_posts: thêm userId INTEGER (mặc định 0 cho bài viết cũ)
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_table ADD COLUMN avatar TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE user_table ADD COLUMN lastWeight REAL DEFAULT NULL")
                db.execSQL("ALTER TABLE media_posts ADD COLUMN userId INTEGER NOT NULL DEFAULT 0")
            }
        }

        // Migration 4->5: Thêm bảng chat_sessions cho lịch sử AI tư vấn
        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS chat_sessions (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        messagesJson TEXT NOT NULL,
                        userId INTEGER NOT NULL DEFAULT 0,
                        createdAt INTEGER NOT NULL
                    )
                """)
            }
        }

        // Migration 5->6: Thêm cột số đo vòng (cổ, eo, hông) cho US Navy formula
        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_table ADD COLUMN neckCircumference REAL DEFAULT NULL")
                db.execSQL("ALTER TABLE user_table ADD COLUMN waistCircumference REAL DEFAULT NULL")
                db.execSQL("ALTER TABLE user_table ADD COLUMN hipCircumference REAL DEFAULT NULL")
            }
        }

        // Migration 6->7: Thêm bảng workout_sessions + cột XP/workoutCount cho user
        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_table ADD COLUMN xpPoints INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE user_table ADD COLUMN workoutCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS workout_sessions (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        userId INTEGER NOT NULL,
                        title TEXT NOT NULL,
                        totalExercises INTEGER NOT NULL DEFAULT 0,
                        completedExercises INTEGER NOT NULL DEFAULT 0,
                        xpEarned INTEGER NOT NULL DEFAULT 0,
                        durationSeconds INTEGER NOT NULL DEFAULT 0,
                        timestamp INTEGER NOT NULL
                    )
                """)
            }
        }

        // Migration 7->8: Thêm bảng water_entries + weight_goals
        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS water_entries (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        userId INTEGER NOT NULL,
                        amountMl INTEGER NOT NULL,
                        timestamp INTEGER NOT NULL
                    )
                """)
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS weight_goals (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        userId INTEGER NOT NULL,
                        targetWeight REAL NOT NULL,
                        startWeight REAL NOT NULL,
                        startDate INTEGER NOT NULL,
                        targetDate INTEGER,
                        note TEXT NOT NULL DEFAULT '',
                        isActive INTEGER NOT NULL DEFAULT 1
                    )
                """                )
            }
        }

        // Migration 9->10: Thêm bảng fasting_sessions cho lịch sử nhịn ăn
        private val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS fasting_sessions (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        startTime INTEGER NOT NULL,
                        endTime INTEGER NOT NULL,
                        modeLabel TEXT NOT NULL,
                        fastingHours INTEGER NOT NULL,
                        durationSeconds INTEGER NOT NULL,
                        completed INTEGER NOT NULL DEFAULT 0
                    )
                """)
            }
        }

        // Migration 8->9: Thêm mục tiêu cá nhân (dailyStepGoal, dailyWaterGoalMl)
        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_table ADD COLUMN dailyStepGoal INTEGER NOT NULL DEFAULT 10000")
                db.execSQL("ALTER TABLE user_table ADD COLUMN dailyWaterGoalMl INTEGER NOT NULL DEFAULT 2000")
            }
        }

        // Migration 10->11: Thêm bảng calorie_entries + cột dailyCalorieGoal cho user
        private val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_table ADD COLUMN dailyCalorieGoal INTEGER NOT NULL DEFAULT 2200")
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS calorie_entries (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        userId INTEGER NOT NULL,
                        amountCalories INTEGER NOT NULL,
                        description TEXT NOT NULL DEFAULT '',
                        mealType TEXT NOT NULL DEFAULT 'SNACK',
                        timestamp INTEGER NOT NULL
                    )
                """)
            }
        }

        // Migration 11->12: Thêm bảng meal_presets cho món ăn yêu thích
        private val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS meal_presets (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        userId INTEGER NOT NULL,
                        name TEXT NOT NULL,
                        calories INTEGER NOT NULL,
                        mealType TEXT NOT NULL DEFAULT 'SNACK',
                        emoji TEXT NOT NULL DEFAULT '🍽️',
                        sortOrder INTEGER NOT NULL DEFAULT 0
                    )
                """)
            }
        }

        // Migration 12->13: Thêm bảng custom_workout_days cho bài tập custom
        private val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS custom_workout_days (
                        dayIndex INTEGER PRIMARY KEY NOT NULL,
                        exercisesJson TEXT NOT NULL,
                        lastModified INTEGER NOT NULL
                    )
                """)
            }
        }

        // Migration 13->14: Thêm allergies, medicalConditions, dietaryPreferences vào user_table
        private val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_table ADD COLUMN allergies TEXT")
                db.execSQL("ALTER TABLE user_table ADD COLUMN medicalConditions TEXT")
                db.execSQL("ALTER TABLE user_table ADD COLUMN dietaryPreferences TEXT")
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "fit_locket_db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
