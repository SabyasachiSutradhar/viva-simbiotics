package simbiotics.library.properties;

import simbiotics.core.boundaries.BoundaryData;
import simbiotics.plugs.interfaces.iHaveMechanism;
import simbiotics.utils.tools.Cloner;

import java.util.Map;

/**
 * Created by jonny on 12/11/17.
 */
public class AdhesiveProperty extends BoundaryData implements iHaveMechanism {
    public String surface_structures = "";

    public AdhesiveProperty(){
        this.property_id = "adhesive";
        this.property_type = "adhesive";
    }
    public AdhesiveProperty(String surface_structures){
        this.surface_structures = surface_structures;
        this.property_id = "adhesive";
        this.property_type = "adhesive";
        addPropertyStructure();
    }


    @Override
    public void resolveMechanism(){
        addPropertyStructure();
    }

    public void addPropertyStructure(){
        addProperty("structures", surface_structures);
    }

    public AdhesiveProperty getCopy(){
        AdhesiveProperty sticky = new AdhesiveProperty();
        sticky.surface_structures = surface_structures;
        sticky.property_id = "adhesive";
        sticky.property_type = "adhesive";

        if(properties != null)
            for(Map.Entry<String, Object> property : properties.entrySet())
                sticky.addProperty(property.getKey(), Cloner.clone(property.getValue()));

        return sticky;
    }

}
