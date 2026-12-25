package io.domc.stillwave;

/** One explicit Walk switch interaction. A permission callback is not a new opt-in. */
final class StepOptIn {
    enum Action { NONE, REQUEST, ENABLE, DISABLE }
    boolean pending,granted;
    long revision;
    Action choose(boolean enabled,boolean walk,boolean hardware,boolean permission,long mixRevision){
        if(!walk||pending||granted)return Action.NONE;
        if(!enabled)return Action.DISABLE;
        if(!hardware)return Action.NONE;
        if(permission)return Action.ENABLE;
        pending=true;revision=mixRevision;return Action.REQUEST;
    }
    boolean result(boolean permission){
        if(!pending)return false;
        pending=false;granted=permission;return true;
    }
    boolean consume(boolean walk,long mixRevision,boolean permission){
        if(!granted)return false;
        granted=false;return walk&&revision==mixRevision&&permission;
    }
}
