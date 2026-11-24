package simbiotics.plugs.interfaces;

import simbiotics.core.objects.BindingSite;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/**
 * Created by jonny on 12/11/17.
 */
public interface iInteraction {
    void serialize(DataOutputStream os) throws IOException;
    void deserialize(DataInputStream is) throws IOException;

    boolean consistsOf(BindingSite a, BindingSite b);
    boolean consistsOf(BindingSite a, String b);

    iInteractionMechanism getInteractionMechanism();

    iInteraction getCopy();

    void setInteractionId(String interaction_id);
    String getInteractionId();
    String getInteractionType();

    void resolveMechanism();

}
