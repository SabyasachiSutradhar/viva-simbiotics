package simbiotics.library.links.triggers.conditions;

import simbiotics.core.boundaries.BoundaryData;
import simbiotics.library.links.triggers.base.Condition;
import simbiotics.utils.annotations.DomainBinding;

/**
 * Created by jonny on 30/01/18.
 */
public class cTouchedSurface extends Condition {

    @DomainBinding(target="surface_properties")
    public String surface_property = "";

    public cTouchedSurface(){ super("touched_surface_with");}
    public cTouchedSurface(String surface_property){
        this();
        this.surface_property = surface_property;
    }

    @Override
    public boolean isTrue(){
        BoundaryData data = agent.getGeometry().getBoundaryData();
        if(surface_property.equals(""))
            return data != null;
        if(data == null)
            return false;
        Object structures = data.getProperty("structures");
        if(structures == null)
            return false;
        return structures.equals(surface_property);
    }

    @Override
    public Condition getCopy(){
        return new cTouchedSurface(surface_property);
    }
}
