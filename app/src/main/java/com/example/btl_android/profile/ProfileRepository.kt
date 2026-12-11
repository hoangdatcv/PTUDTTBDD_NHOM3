package com.example.btl_android.profile

class ProfileRepository(private val dao: ProfileDao) {
    suspend fun get(): ProfileEntity = dao.get() ?: ProfileEntity()

    suspend fun save(profile: ProfileEntity) {
        dao.save(profile)
    }
}
