package simbiotics.plugs.interfaces;

import simbiotics.core.model.World;

/**
 * Created by jonny on 06/11/17.
 */
public interface iInitialCondition {
    String getID();
    void setID(String initial_id);
    String getKey();

    void run(World world);

    iInitialCondition getCopy();

    boolean isOn();
}
