package cat.xlagunas.conference.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.ListView
import androidx.lifecycle.ViewModelProvider
import cat.xlagunas.conference.domain.MediaRequest
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

class MediaSelectorFragment : BottomSheetDialogFragment() {
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View? {
        val listView = ListView(requireContext())
        listView.adapter =
            ArrayAdapter<String>(
                requireContext(),
                android.R.layout.simple_list_item_1,
                arrayOf("Camera and audio", "Camera only", "Audio only"),
            )
        val viewModel = ViewModelProvider(requireActivity()).get(ConferenceViewModel::class.java)

        listView.setOnItemClickListener { _, _, position, _ ->
            val selection =
                when (position) {
                    0 -> MediaRequest(audio = true, video = true)
                    1 -> MediaRequest(audio = false, video = true)
                    2 -> MediaRequest(audio = true, video = false)
                    else -> MediaRequest(audio = false, video = false)
                }
            viewModel.requestedMedia.postValue(selection)
            dismiss()
        }
        return listView
    }
}
