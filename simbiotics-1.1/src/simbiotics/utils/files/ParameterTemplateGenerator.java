package simbiotics.utils.files;

import simbiotics.core.model.Model;
import simbiotics.plugs.base.Exporter;
import simbiotics.library.models.angel_rods.prototype3.RodCol_Parameters6;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;

/**
 * Created by jonny on 05/07/17.
 */
public class ParameterTemplateGenerator {

    public static void main(String[] args){
        try{
            writeParameterTemplate(RodCol_Parameters6.class);
        }catch(IllegalAccessException e){
            e.printStackTrace();
        }
    }

    /** Write a parameter template file for this model **/
    public static void writeParameterTemplate(Model model) throws IllegalAccessException{
        writeParameterTemplate(model.getClass());
    }
    public static void writeParameterTemplate(Class the_class) throws IllegalAccessException {
        System.out.println("--[Simbiotics parameter file generator]--");
        Field[] fields = the_class.getDeclaredFields();

        String class_name = the_class.getSimpleName();

        Exporter exporter = new Exporter("./data/");
        exporter.exporter_id = class_name + "_params";
        exporter.file_extension = ".txt";
        exporter.init(null);

        exporter.println("[Generated parameter file for model '" + the_class + "']");
        exporter.println();
        exporter.println("[set the values of the desired variables, and delete those which you do not wish to set a value for.]");
        exporter.println("[...also, you can write comments by using square brackets as we have]");
        exporter.println();

        System.out.println("\nGenerating parameter file for ["+class_name+"] ");
        System.out.printf("%d fields:%n", fields.length);
        for(Field field : fields){
            if(!Modifier.isPublic(field.getModifiers())){
                System.out.println("...skipping ["+field.getName()+"] as it is a private variable.");
                continue;
            }
            Object value = null;
            try {
                value = field.get(the_class);
            }catch(Exception e){}

            System.out.printf("Loaded [ %s %s %s %s ] %n",
                    Modifier.toString(field.getModifiers()),
                    field.getType().getSimpleName(),
                    field.getName(),
                    formatValue(value)
            );

            exporter.println(field.getName() + " (" + field.getType().getSimpleName() + ") = " + (value == null ? "" : value));
        }
        System.out.println("Successfully generated parameter file, saved in [" + exporter.file_path+exporter.exporter_id+exporter.file_extension + "]");
        exporter.finish();

        System.out.println("\n-----------------------------------------");
    }

    public static String formatValue(Object value){
        String output = "";
        if(value instanceof int[]){
            output = Arrays.toString((int[])value);
        }else if(value instanceof double[]){
            output = Arrays.toString((double[])value);
        }else if(value instanceof boolean[]){
            output = Arrays.toString((boolean[])value);
        }else if(value instanceof long[]){
            output = Arrays.toString((long[])value);
        }else if(value instanceof byte[]){
            output = Arrays.toString((byte[])value);
        }else if(value instanceof char[]){
            output = Arrays.toString((char[])value);
        }else if(value instanceof float[]){
            output = Arrays.toString((float[])value);
        }else if(value instanceof ArrayList){
            ArrayList list = (ArrayList)value;
            for(int i = 0; i < list.size(); i++){
                output += list.get(i);
                if(i < list.size()-1)
                    output += ", ";
            }
        }
        return output;
    }
}
