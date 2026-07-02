package com.jskaleel.reader.domain.usecase

import android.net.Uri
import com.jskaleel.reader.domain.model.OpenPublicationResult
import com.jskaleel.reader.domain.repository.PublicationRepository
import javax.inject.Inject

class OpenPublicationUseCase @Inject constructor(
    private val repository: PublicationRepository,
) {
    suspend operator fun invoke(source: Uri): OpenPublicationResult = repository.open(source)
}
