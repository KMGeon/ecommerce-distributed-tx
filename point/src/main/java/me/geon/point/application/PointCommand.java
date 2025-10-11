package me.geon.point.application;

public class PointCommand {

    public record Reserve(String requestId, Long userId, Long reserveAmount){}
    public record Confirm(String requestId){}
    public record Cancel(String requestId){}

}
