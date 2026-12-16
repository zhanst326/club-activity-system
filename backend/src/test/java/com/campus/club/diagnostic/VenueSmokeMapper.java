package com.campus.club.diagnostic;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** Test-only mapper: verifies actual SQL execution through MyBatis. */
@Mapper
public interface VenueSmokeMapper {

    @Insert("INSERT INTO t_venue_venue (name, capacity, is_open) VALUES (#{name}, #{capacity}, 1)")
    int insertVenue(@Param("name") String name, @Param("capacity") int capacity);

    @Select("SELECT capacity FROM t_venue_venue WHERE name = #{name}")
    Integer findCapacity(@Param("name") String name);

    @Update("UPDATE t_venue_venue SET capacity = #{capacity} WHERE name = #{name}")
    int updateCapacity(@Param("name") String name, @Param("capacity") int capacity);

    @Delete("DELETE FROM t_venue_venue WHERE name = #{name}")
    int deleteVenue(@Param("name") String name);
}
