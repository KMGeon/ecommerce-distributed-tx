package me.geon.tx.keyValue;

import org.springframework.data.keyvalue.repository.KeyValueRepository;

import java.util.List;

public interface PersonRepository extends KeyValueRepository<Person, String> {
    List<Person> findByLastname(String lastname);
    List<Person> findByFirstnameLike(String firstname);
}