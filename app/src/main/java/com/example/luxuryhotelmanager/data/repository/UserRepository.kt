package com.example.luxuryhotelmanager.data.repository

import com.example.luxuryhotelmanager.data.dao.UserDao
import com.example.luxuryhotelmanager.data.entity.UserEntity
import com.example.luxuryhotelmanager.data.entity.UserRole
import kotlinx.coroutines.flow.Flow
import java.security.MessageDigest

class UserRepository(private val userDao: UserDao) {
    fun getAllUsers(): Flow<List<UserEntity>> = userDao.getAllUsers()

    suspend fun login(username: String, password: String): UserEntity? {
        return userDao.login(username, hashPassword(password))
    }

    suspend fun createUser(username: String, password: String, displayName: String, role: UserRole): Long {
        return userDao.insertUser(UserEntity(
            username = username, passwordHash = hashPassword(password),
            displayName = displayName, role = role
        ))
    }

    suspend fun getUserByUsername(username: String): UserEntity? = userDao.getUserByUsername(username)
    suspend fun updateUser(user: UserEntity) = userDao.updateUser(user)
    suspend fun deleteUser(user: UserEntity) = userDao.deleteUser(user)
    suspend fun getUserCount(): Int = userDao.getUserCount()

    fun hashPassword(password: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        return md.digest(password.toByteArray()).joinToString("") { "%02x".format(it) }
    }
}
