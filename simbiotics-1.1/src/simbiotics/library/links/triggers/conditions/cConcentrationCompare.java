package simbiotics.library.links.triggers.conditions;

import simbiotics.library.links.triggers.base.Condition;
import simbiotics.utils.annotations.DomainBinding;

/**
 * Created by jonny on 30/01/18.
 */
public class cConcentrationCompare extends Condition {

    public String chemical_id = "";
    public String relation = "";

    @DomainBinding(target="chemicals")
    public String chemical_id2 = "";


    public cConcentrationCompare(){
        super("concentration_vs_concentration");
    }
    public cConcentrationCompare(String chemical_id, String relation, String chemical_id2){
        this();
        this.chemical_id = chemical_id;
        this.relation = relation;
        this.chemical_id2 = chemical_id2;
    }


    @Override
    public boolean isTrue(){
        double concentration = agent.getGeometry().getExtracellularConcentration(chemical_id);
        double concentration2 = agent.getGeometry().getExtracellularConcentration(chemical_id2);

        if(relation.equals(">")){
            return concentration > concentration2;
        }else if(relation.equals("<")){
            return concentration < concentration2;
        }else if(relation.equals(">=")){
            return concentration >= concentration2;
        }else if(relation.equals("<=")){
            return concentration <= concentration2;
        }
        return false;
    }

    @Override
    public Condition getCopy(){
        return new cConcentrationCompare(chemical_id, relation, chemical_id2);
    }
}
