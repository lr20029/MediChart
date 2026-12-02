package sv.edu.ues.medichart.data.local.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

import sv.edu.ues.medichart.data.local.entity.UserCache;

@Dao
public interface UserDao {

    @Query("SELECT * FROM user_cache WHERE (:category IS NULL OR category = :category) "
            + "ORDER BY fullName ASC")
    List<UserCache> list(String category);

    @Query("SELECT * FROM user_cache WHERE id = :id")
    UserCache findById(long id);

    @Query("SELECT * FROM user_cache WHERE LOWER(email) = LOWER(:email) "
            + "ORDER BY CASE WHEN passwordHash IS NOT NULL THEN 0 ELSE 1 END LIMIT 1")
    UserCache findByEmail(String email);

    @Query("SELECT * FROM user_cache WHERE (:query IS NULL OR :query = '' "
            + "OR LOWER(fullName) LIKE '%' || LOWER(:query) || '%' "
            + "OR LOWER(email) LIKE '%' || LOWER(:query) || '%' "
            + "OR LOWER(code) LIKE '%' || LOWER(:query) || '%') "
            + "AND (:category IS NULL OR :category = 'ALL' "
            + "OR category = :category OR category = 'ALL') "
            + "AND (:category IS NULL OR :category = 'ALL' "
            + "OR (:category = 'DOCTOR' AND UPPER(role) = 'DOCTOR') "
            + "OR (:category = 'PATIENT' AND UPPER(role) = 'PACIENTE') "
            + "OR (:category = 'LAB' AND UPPER(role) = 'LABORATORIO')) "
            + "ORDER BY fullName ASC")
    List<UserCache> search(String query, String category);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(UserCache row);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertAll(List<UserCache> rows);

    @Query("DELETE FROM user_cache WHERE id = :id")
    void deleteById(long id);

    @Query("DELETE FROM user_cache WHERE category = :category")
    void deleteCategory(String category);
}
