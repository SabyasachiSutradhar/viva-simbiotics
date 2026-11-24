package simbiotics.utils.resolvers;

import simbiotics.plugs.interfaces.iHaveMechanism;

import java.util.ArrayList;

/**
 * Created by jonny on 12/11/17.
 */
public class MechanismResolver {

    public static ArrayList<iHaveMechanism> modules;

    public static void add(iHaveMechanism module){
        if(modules == null)
            modules = new ArrayList<>();
        modules.add(module);
    }

    public static void resolveAllMechanisms(){
        for(iHaveMechanism module : modules)
            module.resolveMechanism();
    }
}
