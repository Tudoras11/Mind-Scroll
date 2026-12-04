package ro.tudoras11.mindscroll.data.db

import androidx.room.TypeConverter
import java.time.Instant

class Converters {
    @TypeConverter fun fromInstant(i: Instant?): Long? = i?.toEpochMilli()
    @TypeConverter fun toInstant(ms: Long?): Instant? = ms?.let(Instant::ofEpochMilli)
}
