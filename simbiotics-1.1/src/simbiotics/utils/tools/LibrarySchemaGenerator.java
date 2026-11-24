package simbiotics.utils.tools;

import simbiotics.core.engine.Library;
import simbiotics.utils.json.BindingField;
import simbiotics.core.engine.Constants;

import java.io.BufferedWriter;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;

/**
 * Created by jonny on 21/07/18.
 */
public class LibrarySchemaGenerator {

    public static void main(String[] args){
        Constants.loadDefault();
        Library.loadPublic();
        createLibrarySchema("system/model_schema.json");
    }

    public static void createLibrarySchema(String file){
        saveSchema(generateSchema(), file);
    }

    public static void saveSchema(String schema, String file){
        try (Writer writer = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(file), "utf-8"))) {
            writer.write(schema);
        }catch(Exception e){

        }
    }

    public static String generateSchema(){
        //String schema = "{'type':'object', 'required': ['id', 'data'], 'properties': { 'id': {'type':'string'}, 'data': { 'anyOf': [ { 'type': [ 'string', 'number', 'integer', 'boolean', 'object', 'null' ] }, {'type':'array', 'items': { 'anyOf' : [ ";
        String schema = "{'type':'object', 'required': ['id', 'data'], 'properties': { 'id': {'type':'string'}, 'data': { 'type':'array', 'items': { 'anyOf' : [ ";

        schema = generateSchemaRoots(schema);

        schema += "] } } } }";
        return schema;
    }

    public static String generateSchemaRoots(String schema){
        schema = generateSchemaRootModule("world", Library.world, schema);
        schema += ",";
        schema = generateSchemaRootModule("behaviours", Library.behaviours, schema);
        schema += ",";
        schema = generateSchemaRootModule("chemicals", Library.chemicals, schema);
        schema += ",";
        schema = generateSchemaRootModule("interactions", Library.interactions, schema);
        schema += ",";
        schema = generateSchemaRootModule("interaction_mechanisms", Library.interaction_mechanisms, schema);
        schema += ",";
        schema = generateSchemaRootModule("surface_properties", Library.surface_properties, schema);
        schema += ",";
        schema = generateSchemaRootModule("states", Library.states, schema);
        schema += ",";
        schema = generateSchemaRootModule("links", Library.links, schema);
        schema += ",";
        schema = generateSchemaRootModule("morphologies", Library.morphologies, schema);
        schema += ",";
        schema = generateSchemaRootModule("exporters", Library.exporters, schema);
        schema += ",";
        schema = generateSchemaRootModule("schedules", Library.schedules, schema);
        schema += ",";
        schema = generateSchemaRootModule("devices", Library.devices, schema);
        schema += ",";
        schema = generateSchemaRootModule("initial_conditions", Library.initial_conditions, schema);
        schema += ",";
        schema = generateSchemaRootModule("species", Library.species, schema);
        schema += ",";
        schema = generateSchemaRootModule("conditions", Library.conditions, schema);
        schema += ",";
        schema = generateSchemaRootModule("actions", Library.actions, schema);
        schema += ",";
        schema = generateSchemaRootModule("boundaries", Library.boundaries, schema);
        schema += ",";
        schema = generateSchemaRootModule("forces", Library.forces, schema);
        schema += ",";
        schema = generateSchemaRootModule("drawers", Library.drawers, schema);
        schema += ",";
        schema = generateSchemaConstants(schema);
        return schema;
    }

    public static String generateSchemaRootModule(String root_module, HashMap map, String schema){
        schema += "{'required': ['id', 'data'], 'properties': { 'id': {'type':'string', 'enum':['"+root_module+"']}, 'data': { 'anyOf': [";
        schema = generateSchemaChildModules(map, schema);
        schema += "] } } }";
        return schema;
    }

    public static String generateSchemaChildModules(HashMap<String, Object> map, String schema){
        for(Map.Entry<String, Object> entry : map.entrySet()){
            String module_id = entry.getKey();
            Object module = entry.getValue();
            schema += "{'required': ['id', 'data'], 'properties': { 'id': {'type':'string', 'enum':['" + module_id + "']}, 'data': { 'anyOf': [";
            schema = generateSchemaModuleFields(module, schema);
            schema += "] } } },";
        }
        return removeLastChar(schema);
    }

    public static String generateSchemaModuleFields(Object module, String schema){
        for(Field field : module.getClass().getFields()){
            String field_name = field.getName();
            String field_type = field.getType().getSimpleName();
            try{
                Object field_value = field.get(module);
            }catch(IllegalAccessException e){
                e.printStackTrace();
            }

            schema += "{'type':'object', 'required': ['id', 'data'], 'properties': { 'id': {'type':'string', 'enum':['" + field_name + "']}, 'data': { ";

            if(field.isAnnotationPresent(BindingField.class)){
                System.out.println(module.toString());
                schema += "'type':'string'";
            }else{
                switch(field_type){
                    case "Float":
                    case "float":
                    case "Double":
                    case "double":
                        schema += "'type':'number'";
                        break;
                    case "Integer":
                    case "int":
                        schema += "'type':'integer'";
                        break;
                    case "String":
                    case "string":
                        schema += "'type':'string'";
                        break;
                    case "ArrayList":
                    case "List":
                        schema += "'type':'array'";
                        break;
                    case "HashMap":
                    case "Map":
                        schema += "'type':'object'";
                        break;
                    default:
                        schema += "'type':'object'";
                        break;
                }
            }
            schema += "} } },";
        }
        return removeLastChar(schema);
    }

    public static String generateSchemaConstants(String schema){
        schema += "{'required': ['id', 'data'], 'properties': { 'id': {'type':'string', 'enum':['constants']}, 'data': { 'anyOf': [";
        for(Map.Entry<String, Double> entry : Constants.getConstants().entrySet()){
            String module_id = entry.getKey();
            schema += "{'required': ['id', 'data'], 'properties': { 'id': {'type':'string', 'enum':['" + module_id + "']}, 'data': { 'type':'number' } } },";
        }
        schema = removeLastChar(schema);
        schema += "] } } }";
        return schema;
    }

    private static String removeLastChar(String str) {
        return str.substring(0, str.length() - 1);
    }
}
