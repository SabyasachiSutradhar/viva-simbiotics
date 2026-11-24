package simbiotics.library.models.pulse_generator.july.data;

import java.util.HashMap;

/**
 * Created by jonny on 24/07/17.
 */
public class ObjectHolder {
    public HashMap<String, Object> objects;

    public void addObject(String object_id, Object object){
        if(objects == null)
            objects = new HashMap<>();
        objects.put(object_id, object);
    }
}
