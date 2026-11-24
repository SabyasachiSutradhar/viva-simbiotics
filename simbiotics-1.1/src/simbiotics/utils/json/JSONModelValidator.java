package simbiotics.utils.json;

/**
 * Created by jonny on 19/07/18.
 */
public class JSONModelValidator {

    public static void main(String[] args){
        if(args.length < 2)
            return;

        String model_file = args[0];
        String library_file = args[1];

        boolean result = checkModelValidForLibrary(model_file, library_file);
    }

    public static boolean checkModelValidForLibrary(String model_file, String library_file){
        return false;
    }


}
