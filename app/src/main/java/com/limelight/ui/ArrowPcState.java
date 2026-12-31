package com.limelight.ui;

import com.limelight.R;
import com.limelight.nvstream.http.ComputerDetails;
import com.limelight.nvstream.http.PairingManager;

/** What a PC is doing in plain words, and what tapping it does. The card and the tap both read it here. */
public enum ArrowPcState {
    READY(R.string.pcview_menu_header_online, R.string.ar_pc_open),
    RUNNING(R.string.ar_pc_running, R.string.ar_pc_open),
    UNPAIRED(R.string.ar_pc_unpaired, R.string.ar_pc_pair),
    OFFLINE(R.string.pcview_menu_header_offline, R.string.ar_pc_options),
    CHECKING(R.string.ar_pc_checking, R.string.ar_pc_options);

    public final int label, action;

    ArrowPcState(int label, int action) {
        this.label = label;
        this.action = action;
    }

    public boolean online() { return this == READY || this == RUNNING || this == UNPAIRED; }

    public static ArrowPcState of(ComputerDetails pc) {
        if (pc.state == ComputerDetails.State.OFFLINE) return OFFLINE;
        if (pc.state != ComputerDetails.State.ONLINE) return CHECKING;
        if (pc.pairState != PairingManager.PairState.PAIRED) return UNPAIRED;
        return pc.runningGameId != 0 ? RUNNING : READY;
    }
}
