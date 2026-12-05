package cat.xlagunas.contact.di

import cat.xlagunas.contact.data.ContactCacheImpl
import cat.xlagunas.contact.data.ContactRepositoryImpl
import cat.xlagunas.contact.data.ContactsApi
import cat.xlagunas.contact.domain.ContactCache
import cat.xlagunas.contact.domain.ContactRepository
import dagger.Module
import dagger.Provides
import io.ktor.client.HttpClient

@Module
class ContactModule {
    @Provides
    fun provideContactRepository(contactRepository: ContactRepositoryImpl): ContactRepository {
        return contactRepository
    }

    @Provides
    fun provideContactsApi(client: HttpClient): ContactsApi = ContactsApi(client)

    @Provides
    fun provideContactCache(contactCache: ContactCacheImpl): ContactCache {
        return contactCache
    }
}
