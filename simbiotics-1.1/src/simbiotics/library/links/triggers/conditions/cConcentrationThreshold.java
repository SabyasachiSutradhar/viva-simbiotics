package simbiotics.library.links.triggers.conditions;

import simbiotics.library.links.triggers.base.Condition;

/**
 * Created by jonny on 30/01/18.
 */
public class cConcentrationThreshold extends Condition {

    public String chemical_id = "";
    public String relation = "";
    public double value = 0;
    public boolean use_state = false;
    public boolean use_extracellular = false;

    public cConcentrationThreshold(){
        super("concentration_threshold");
    }
    public cConcentrationThreshold(String chemical_id, String relation, double value){
        this();
        this.chemical_id = chemical_id;
        this.relation = relation;
        this.value = value;
    }

    @Override
    public boolean isTrue(){
        double concentration = use_extracellular ? agent.getGeometry().getExtracellularConcentration(chemical_id) : use_state ? (double)agent.getState(chemical_id).getValue() : agent.getGeometry().getIntracellularConcentration(chemical_id);
        if(relation.equals(">")){
            return concentration > value;
        }else if(relation.equals("<")){
            return concentration < value;
        }else if(relation.equals(">=")){
            return concentration >= value;
        }else if(relation.equals("<=")){
            return concentration <= value;
        }
        return false;
    }

    @Override
    public Condition getCopy(){
        return new cConcentrationThreshold(chemical_id, relation, value);
    }
}
