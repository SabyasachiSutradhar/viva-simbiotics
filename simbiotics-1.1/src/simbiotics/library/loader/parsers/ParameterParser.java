package simbiotics.library.loader.parsers;

import cx3dp.utilities.HashT;
import simbiotics.core.engine.SimbioticsConfig;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;

/**
 * Created by jonny on 05/07/17.
 */
public class ParameterParser implements iParser {
    public static HashT<String, String> parameter_map = new HashT<>();

    public static void parse(String parameter_file){
        SimbioticsConfig.parameters = parameter_file;
        try{
            try(BufferedReader reader = new BufferedReader(new FileReader(parameter_file))){

                int n = 0;
                while(true){
                    if(n++ == 0)
                        setModelFile(reader);

                    String line = reader.readLine();
                    if(line == null)
                        break;
                    if(line.equals(""))
                        continue;
                    if(line.toCharArray()[0] == '[')
                        continue;
                    String[] tokens = line.split(" = ");
                    String value = tokens[1].split(" \\(")[0];
                    String[] field_tokens = tokens[0].split(" \\(");
                    String field_name = field_tokens[0];
                    String field_type = "";
                    if(field_tokens.length > 1)
                       field_type = field_tokens[1].split("\\)")[0];

                    parameter_map.put(field_name, value);
                }
            }
        }catch(IOException e1){
            e1.printStackTrace();
        }
    }

    public static void setModelFile(BufferedReader reader) throws IOException {
        String line = reader.readLine();
        String[] tokens = line.split("'");
        String full = tokens[1];
        String the_class = tokens[1].split(" ")[1];
        SimbioticsConfig.model_file = the_class;
    }
}
