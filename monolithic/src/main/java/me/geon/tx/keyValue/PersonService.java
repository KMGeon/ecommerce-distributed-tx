package me.geon.tx.keyValue;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class PersonService {
    @Autowired
    private PersonRepository repository; // 자동으로 주입됨

    public void test() {
        Person person = new Person();
        person.setUuid(java.util.UUID.randomUUID().toString());
        person.setFirstname("kim");
        person.setLastname("mugeon");

        repository.save(person);
    }

    public void test2(String firstname) {
        List<Person> byFirstnameLike = repository.findByFirstnameLike(firstname);
        System.out.println("byFirstnameLike = " + byFirstnameLike);
    }
}