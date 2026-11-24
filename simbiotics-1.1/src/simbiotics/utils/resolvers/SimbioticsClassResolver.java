package simbiotics.utils.resolvers;

/**
 * Created by jonny on 08/11/17.
 */
public class SimbioticsClassResolver {
    public static Class<?> findClassByName(String name){
        final Package[] packages = Package.getPackages();

        for(int i = 0; i < packages.length; i++){
            try{
                Class the_class = Class.forName(packages[i].getName() + "." + name);
                return the_class;
            }catch(ClassNotFoundException e){

            }
        }
        return null;
    }
}