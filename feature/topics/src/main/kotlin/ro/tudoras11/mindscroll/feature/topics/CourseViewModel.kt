package ro.tudoras11.mindscroll.feature.topics

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import ro.tudoras11.mindscroll.data.StudyRepository
import ro.tudoras11.mindscroll.data.themeSpec
import ro.tudoras11.mindscroll.designsystem.DefaultPalette
import ro.tudoras11.mindscroll.model.Palette
import javax.inject.Inject

data class CourseUi(val title: String, val html: String, val palette: Palette, val font: String)

@HiltViewModel
class CourseViewModel @Inject constructor(savedState: SavedStateHandle, study: StudyRepository) : ViewModel() {
    val topicId: String = checkNotNull(savedState["id"])

    /** Din „Vezi în curs”: capitolul la care se deschide pagina, de la 0. */
    val chapter: Int? = savedState.get<String>("chapter")?.toIntOrNull()

    /** Citit o dată: un sync în timpul lecturii nu reîncarcă pagina. */
    val state: StateFlow<CourseUi?> = flow {
        val topic = study.topics.first().firstOrNull { it.id == topicId } ?: return@flow
        val html = study.course(topicId) ?: return@flow
        val spec = topic.themeSpec()
        emit(CourseUi(topic.title, html, spec?.palette?.orDefault() ?: DefaultPalette, spec?.font ?: "sans"))
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)
}
