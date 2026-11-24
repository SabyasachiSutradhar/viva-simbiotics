package simbiotics.library.behaviour.general;

import simbiotics.plugs.base.Behaviour;
import simbiotics.plugs.interfaces.iBehaviour;
import simbiotics.utils.json.JSONObject;
import simbiotics.utils.tools.Cloner;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/**
 * Created by jonny on 26/06/17.
 */
public class CellularProperties extends Behaviour {

    public HashMap<String, Object> properties;

    /** Constructors and copy **/
    public CellularProperties(){
        this.behaviour_type = "property_holder";
        this.properties = new HashMap<>();
    }
    public iBehaviour getCopy(){
        CellularProperties property_holder = new CellularProperties();
        property_holder.behaviour_id = behaviour_id;
        property_holder.inheritance_probability = inheritance_probability;

        for(Map.Entry<String, Object> property : properties.entrySet())
            property_holder.addProperty(property.getKey(), Cloner.clone(property.getValue()));
        return property_holder;
    }

    /** Apply the changes synchronously at each timestep (run is called on all modules, then apply) **/
    @Override
    public void apply(){

    }

    /** Run the module at each iteration **/
    public void run(){

    }

    public HashMap<String, Object> getProperties(){
        return properties;
    }

    public Object getProperty(String property_id){
        return properties.get(property_id);
    }

    public void addProperty(String property_id, Object property_value){
        properties.put(property_id, property_value);
    }

    /** Parse JSON parameter_map **/
    public void parseJSONParameters(JSONObject module_data){

    }


    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Serialization         		////////////////////
    ////////////////////////////////////////////////////////////////////////

    @Override
    public void deserialize(DataInputStream is) throws IOException{

    }

    @Override
    public void serialize(DataOutputStream os) throws IOException {

    }
}
