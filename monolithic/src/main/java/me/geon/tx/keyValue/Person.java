package me.geon.tx.keyValue;

import lombok.Data;
import lombok.ToString;
import org.springframework.data.annotation.Id;
import org.springframework.data.keyvalue.annotation.KeySpace;

@Data
@ToString
@KeySpace("person")
class Person {
    @Id
    String uuid;
    String firstname;
    String lastname;
}