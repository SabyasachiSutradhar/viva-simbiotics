package simbiotics.library.initial_conditions;

import simbiotics.plugs.interfaces.iInitialCondition;
import simbiotics.utils.annotations.DomainBinding;
import simbiotics.utils.annotations.TypeBinding;

/**
 * Created by jonny on 09/11/17.
 */
public abstract class InitialCondition implements iInitialCondition {


    @DomainBinding(target="initial_conditions")
    public String initial_condition_id = "";
    @TypeBinding(type="initial_conditions")
    public String initial_condition_key = "";
    public boolean on = true;

    public InitialCondition(String initial_condition_key){
        this.initial_condition_key = initial_condition_key;
        this.initial_condition_id = initial_condition_key;
    }
    @Override
    public String getID(){
        return initial_condition_id;
    }
    public String getKey(){ return initial_condition_key; }

    @Override
    public void setID(String initial_id){
        this.initial_condition_id = initial_id;
    }

    @Override
    public boolean isOn(){
        return on;
    }
}
