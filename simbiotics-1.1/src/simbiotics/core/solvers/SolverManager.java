package simbiotics.core.solvers;

import java.util.HashMap;

/**
 * Created by jonny on 28/07/17.
 */
public class SolverManager {


    public static HashMap<String, Boolean> solvers_active;

    public static void loadDefault(){
        solvers_active = new HashMap<>();
        solvers_active.put("diffusion", true);
        solvers_active.put("biology", true);
        solvers_active.put("prefetch", true);
        solvers_active.put("physics", true);
    }

    public static boolean isSolverActive(String solver_id){
        if(solvers_active == null)
            return false;
        return solvers_active.get(solver_id);
    }

    public static void setSolverActive(String solver_id, boolean active){
        if(solvers_active == null)
            solvers_active = new HashMap<>();
        solvers_active.put(solver_id, active);
    }

}
