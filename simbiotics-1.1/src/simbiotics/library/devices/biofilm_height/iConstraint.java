package simbiotics.library.devices.biofilm_height;

import simbiotics.plugs.interfaces.iState;

/**
 * Created by jonny on 21/06/17.
 */
public interface iConstraint {
    boolean equate(iState state);
}
