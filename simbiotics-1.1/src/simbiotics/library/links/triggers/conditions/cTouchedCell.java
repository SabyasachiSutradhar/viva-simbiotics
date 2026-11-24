package simbiotics.library.links.triggers.conditions;

import simbiotics.plugs.base.Geometry;
import simbiotics.library.links.triggers.base.Condition;
import simbiotics.utils.annotations.DomainBinding;

/**
 * Created by jonny on 30/01/18.
 */
public class cTouchedCell extends Condition {

    @DomainBinding(target="species")
    public String species_id = "";

    public cTouchedCell(){
        super("touched_cell");
    }
    public cTouchedCell(String species_id){
        this();
        this.species_id = species_id;
    }

    @Override
    public boolean isTrue(){
        for(Geometry geometry : agent.getBody().getContactingGeometries())
            if(geometry.getAgent().getAgentType().equals(species_id))
                return true;
        return false;
    }

    @Override
    public Condition getCopy(){
        return new cTouchedCell(species_id);
    }
}
