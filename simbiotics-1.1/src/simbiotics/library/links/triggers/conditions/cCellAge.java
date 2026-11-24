package simbiotics.library.links.triggers.conditions;

import simbiotics.core.model.World;
import simbiotics.library.links.triggers.base.Condition;

/**
 * Created by jonny on 30/01/18.
 */
public class cCellAge extends Condition {

    public double age;


    public cCellAge(){
        super("cell_age");
    }
    public cCellAge(double age){
        this();
        this.age = age;
    }


    @Override
    public boolean isTrue(){
        return World.getInstance().getWorldTime() > agent.getCreationTime() + age;
    }

    @Override
    public Condition getCopy(){
        return new cCellAge(age);
    }
}
