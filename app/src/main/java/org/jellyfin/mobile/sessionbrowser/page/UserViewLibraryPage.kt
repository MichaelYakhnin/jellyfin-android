package org.jellyfin.mobile.sessionbrowser.page

import android.content.Context
import org.jellyfin.mobile.R
import org.jellyfin.mobile.app.AppPreferences
import org.jellyfin.mobile.sessionbrowser.LibraryItemAction
import org.jellyfin.mobile.sessionbrowser.LibraryPageElement
import org.jellyfin.mobile.sessionbrowser.LibraryRoute
import org.jellyfin.mobile.sessionbrowser.SessionBrowserCallback
import org.jellyfin.mobile.sessionbrowser.libraryPage
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.exception.ApiClientException
import org.jellyfin.sdk.api.client.extensions.artistsApi
import org.jellyfin.sdk.api.client.extensions.itemsApi
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.CollectionType
import timber.log.Timber
import java.util.UUID

/**
 * Whether all items fit in a single page, so that they can be shown without grouping them by letter first.
 * Falls back to grouping when the item count can't be retrieved.
 */
private suspend fun fitsSinglePage(getItemCount: suspend () -> Int): Boolean = try {
    getItemCount() <= SessionBrowserCallback.MAX_PAGE_SIZE
} catch (e: ApiClientException) {
    Timber.e(e, "Unable to retrieve item count")
    false
}

private suspend fun ApiClient.getItemCount(libraryId: UUID, itemType: BaseItemKind): Int =
    itemsApi.getItems(
        parentId = libraryId,
        includeItemTypes = listOf(itemType),
        recursive = true,
        enableTotalRecordCount = true,
        limit = 1,
    ).content.totalRecordCount

private suspend fun ApiClient.getArtistCount(libraryId: UUID): Int =
    artistsApi.getArtists(
        parentId = libraryId,
        enableTotalRecordCount = true,
        limit = 1,
    ).content.totalRecordCount

val UserViewLibraryPage = { context: Context, api: ApiClient, appPreferences: AppPreferences ->
    libraryPage<LibraryRoute.Library> { route, offset, limit ->
        buildList {
            val isMusic = route.collectionType == CollectionType.MUSIC
            val isBooks = route.collectionType == CollectionType.BOOKS
            val groupByLetter = appPreferences.androidAutoGroupByLetter

            if (isMusic) {
                val showAllAlbums = !groupByLetter && fitsSinglePage { api.getItemCount(route.libraryId, BaseItemKind.MUSIC_ALBUM) }
                add(
                    LibraryPageElement.Item(
                        title = context.getString(R.string.media_service_car_section_albums),
                        iconRes = R.drawable.ic_album,
                        action = LibraryItemAction.Navigate(
                            if (showAllAlbums) LibraryRoute.Albums(route.libraryId) else LibraryRoute.AlbumsAlpha(route.libraryId),
                        ),
                    ),
                )

                val showAllArtists = !groupByLetter && fitsSinglePage { api.getArtistCount(route.libraryId) }
                add(
                    LibraryPageElement.Item(
                        title = context.getString(R.string.media_service_car_section_artists),
                        iconRes = R.drawable.ic_artist,
                        action = LibraryItemAction.Navigate(
                            if (showAllArtists) LibraryRoute.Artists(route.libraryId) else LibraryRoute.ArtistsAlpha(route.libraryId),
                        ),
                    ),
                )
            }

            if (isBooks) {
                val showAllAudioBooks = !groupByLetter && fitsSinglePage { api.getItemCount(route.libraryId, BaseItemKind.AUDIO_BOOK) }
                add(
                    LibraryPageElement.Item(
                        title = context.getString(R.string.media_service_car_section_audiobooks),
                        iconRes = R.drawable.ic_audiobooks,
                        action = LibraryItemAction.Navigate(
                            if (showAllAudioBooks) {
                                LibraryRoute.AudioBooks(route.libraryId)
                            } else {
                                LibraryRoute.AudioBooksAlpha(route.libraryId)
                            },
                        ),
                    ),
                )
            }

            add(
                LibraryPageElement.Item(
                    title = context.getString(R.string.media_service_car_section_favorites),
                    iconRes = R.drawable.ic_favorite,
                    action = LibraryItemAction.Navigate(LibraryRoute.Favorites(route.libraryId)),
                ),
            )

            add(
                LibraryPageElement.Item(
                    title = context.getString(R.string.media_service_car_section_genres),
                    iconRes = R.drawable.ic_genres,
                    action = LibraryItemAction.Navigate(LibraryRoute.Genres(route.libraryId)),
                ),
            )

            add(
                LibraryPageElement.Item(
                    title = context.getString(R.string.media_service_car_section_recents),
                    iconRes = R.drawable.ic_recently_played,
                    action = LibraryItemAction.Navigate(LibraryRoute.Recent(route.libraryId)),
                ),
            )
        }.drop(offset).take(limit)
    }
}
