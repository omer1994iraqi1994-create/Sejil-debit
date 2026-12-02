package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DebtDao {

  @Query("SELECT * FROM customers ORDER BY name ASC")
  fun observeAllCustomers(): Flow<List<CustomerEntity>>

  @Query("SELECT * FROM transactions ORDER BY timestamp DESC")
  fun observeAllTransactions(): Flow<List<TransactionEntity>>

  @Query("SELECT * FROM customers WHERE id = :customerId LIMIT 1")
  fun observeCustomerById(customerId: Long): Flow<CustomerEntity?>

  @Query("SELECT * FROM transactions WHERE customerId = :customerId ORDER BY timestamp DESC")
  fun observeTransactionsForCustomer(customerId: Long): Flow<List<TransactionEntity>>

  @Transaction
  @Query("SELECT * FROM customers ORDER BY name ASC")
  fun observeCustomersWithTransactions(): Flow<List<CustomerWithTransactions>>

  @Transaction
  @Query("SELECT * FROM customers WHERE id = :customerId LIMIT 1")
  fun observeCustomerWithTransactions(customerId: Long): Flow<CustomerWithTransactions?>

  @Query(
    "SELECT * FROM customers WHERE name LIKE '%' || :query || '%' OR phone LIKE '%' || :query || '%' ORDER BY name ASC"
  )
  fun searchCustomers(query: String): Flow<List<CustomerEntity>>

  @Query("SELECT * FROM customers")
  suspend fun getAllCustomersOnce(): List<CustomerEntity>

  @Query("SELECT * FROM transactions")
  suspend fun getAllTransactionsOnce(): List<TransactionEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertCustomer(customer: CustomerEntity): Long

  @Update
  suspend fun updateCustomer(customer: CustomerEntity)

  @Query("DELETE FROM customers WHERE id = :customerId")
  suspend fun deleteCustomerById(customerId: Long)

  @Query("UPDATE customers SET lastReminderAt = :timestamp WHERE id = :customerId")
  suspend fun updateLastReminderAt(customerId: Long, timestamp: Long)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertTransaction(transaction: TransactionEntity): Long

  @Update
  suspend fun updateTransaction(transaction: TransactionEntity)

  @Query("DELETE FROM transactions WHERE id = :transactionId")
  suspend fun deleteTransactionById(transactionId: Long)

  @Query("DELETE FROM transactions")
  suspend fun clearAllTransactions()

  @Query("DELETE FROM customers")
  suspend fun clearAllCustomers()

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertCustomers(customers: List<CustomerEntity>)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertTransactions(transactions: List<TransactionEntity>)

  @Transaction
  suspend fun replaceAllData(
    customers: List<CustomerEntity>,
    transactions: List<TransactionEntity>,
  ) {
    clearAllTransactions()
    clearAllCustomers()
    insertCustomers(customers)
    insertTransactions(transactions)
  }
}
