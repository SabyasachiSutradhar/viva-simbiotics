package simbiotics.library.links.triggers.conditions;

import simbiotics.core.model.World;
import simbiotics.library.links.triggers.base.Condition;

/**
 * Created by jonny on 30/01/18.
 */
public class cWorldTime extends Condition {

    public String relation = ">=";
    public double time = 100;


    public cWorldTime(){
        super("world_time");
    }
    public cWorldTime(double time, String relation){
        this();
        this.time = time;
        this.relation = relation;
    }


    @Override
    public boolean isTrue(){
        double world_time = World.getInstance().getWorldTime();
        if(relation.equals(">"))
            return world_time > time;
        else if(relation.equals(">="))
            return world_time >= time;
        else if(relation.equals("=="))
            return world_time == time;
        else if(relation.equals("<"))
            return world_time < time;
        else if(relation.equals("<="))
            return world_time <= time;
        return false;
    }

    @Override
    public Condition getCopy(){
        return new cWorldTime(time, relation);
    }
}
