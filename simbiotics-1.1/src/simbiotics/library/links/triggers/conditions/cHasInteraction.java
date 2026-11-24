package simbiotics.library.links.triggers.conditions;

import simbiotics.core.objects.PhysicalBond;
import simbiotics.library.links.triggers.base.Condition;

import java.util.ArrayList;

/**
 * Created by jonny on 30/01/18.
 */
public class cHasInteraction extends Condition {

    public String interaction_id = "";
    public String relation = "";
    public double value = 0;


    public cHasInteraction(){
        super("has_interactions");
    }
    public cHasInteraction(String interaction_id, String relation, double value){
        this();
        this.interaction_id = interaction_id;
        this.relation = relation;
        this.value = value;
    }


    @Override
    public boolean isTrue(){
        int counter = 0;
        ArrayList<PhysicalBond> interactions = agent.getBody().getPhysicalBonds();
        for(PhysicalBond interaction : interactions)
            if(interaction.interaction_id.equals(this.interaction_id))
                counter++;

        if(relation.equals(">")){
            return counter > value;
        }else if(relation.equals("<")){
            return counter < value;
        }else if(relation.equals(">=")){
            return counter >= value;
        }else if(relation.equals("<=")){
            return counter <= value;
        }
        return false;
    }

    @Override
    public Condition getCopy(){
        return new cHasInteraction(interaction_id, relation, value);
    }
}
