package kienzle.calendar;

/*
 * Copyright 2024 Siegfried Kienzle
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class ReasonSelectionDialog extends JDialog {

    private List<JCheckBox> checkBoxes;
    private List<String> selectedReasons;
    private JCheckBox jCheckBoxHoliday;
    private JTextField jTextFieldHoliday;
    private JCheckBox jCheckBoxSpecial;
    private JTextField jTextFieldSpecial;

    public ReasonSelectionDialog(Frame owner, List<String> reasons, boolean isSunday) {
        this(owner, reasons, isSunday, null, "");
    }

    public ReasonSelectionDialog(Frame owner, List<String> reasons, boolean isSunday,
                                 String automaticHolidayName, String currentReasons) {
        super(owner, "Select Reasons", true);

        checkBoxes = new ArrayList<>();
        selectedReasons = new ArrayList<>();

        JPanel panel = new JPanel();
        panel.setLayout(new GridLayout(reasons.size() + 4, 1, 4, 4));

        jCheckBoxHoliday = new JCheckBox("Feiertag:");
        jTextFieldHoliday = new JTextField();
        jTextFieldHoliday.setEnabled(false);
        boolean hasAutomaticHoliday = automaticHolidayName != null;
        if (hasAutomaticHoliday) {
            jCheckBoxHoliday.setSelected(true);
            jCheckBoxHoliday.setEnabled(false);
            jTextFieldHoliday.setText(automaticHolidayName);
        } else {
            String manualHoliday = ReasonEncoder.findHoliday(currentReasons);
            if (manualHoliday != null) {
                jCheckBoxHoliday.setSelected(true);
                jTextFieldHoliday.setText(manualHoliday);
            }
        }

        // Free form reason for local exceptions such as a club paper collection.
        jCheckBoxSpecial = new JCheckBox("Sonderfall (z.B. Vereinssammlung):");
        jTextFieldSpecial = new JTextField();
        jTextFieldSpecial.setEnabled(false);
        String currentSpecial = ReasonEncoder.findSpecial(currentReasons);
        if (currentSpecial != null) {
            jCheckBoxSpecial.setSelected(true);
            jTextFieldSpecial.setText(currentSpecial);
            jTextFieldSpecial.setEnabled(true);
        }

        Set<String> currentReasonSet = new HashSet<>(Arrays.asList(currentReasons.split("\\n")));
        if(!isSunday) {
            for (String reason : reasons) {
                JCheckBox checkBox = new JCheckBox(reason);
                checkBox.setSelected(currentReasonSet.contains(reason));
                checkBox.addActionListener(new ActionListener() {
                    @Override
                    public void actionPerformed(ActionEvent e) {
                        updateHolidayComponents();
                    }
                });
                panel.add(checkBox);
                checkBoxes.add(checkBox);
            }
        }

        jCheckBoxHoliday.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                updateCheckBoxComponents();
            }
        });

        jCheckBoxSpecial.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                jTextFieldSpecial.setEnabled(jCheckBoxSpecial.isSelected());
            }
        });

        panel.add(jCheckBoxHoliday);
        panel.add(jTextFieldHoliday);
        panel.add(jCheckBoxSpecial);
        panel.add(jTextFieldSpecial);

        JButton okButton = new JButton("OK");
        okButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (jCheckBoxSpecial.isSelected() && jTextFieldSpecial.getText().trim().isEmpty()) {
                    JOptionPane.showMessageDialog(ReasonSelectionDialog.this,
                            "Bitte den Text fuer den Sonderfall eingeben.",
                            "Sonderfall", JOptionPane.WARNING_MESSAGE);
                    return;
                }

                selectedReasons.clear();
                if (jCheckBoxHoliday.isSelected()) {
                    if (hasAutomaticHoliday) {
                        addSelectedCollectionReasons();
                    } else if (!jTextFieldHoliday.getText().trim().isEmpty()) {
                        selectedReasons.add(ReasonEncoder.encodeHoliday(jTextFieldHoliday.getText()));
                    }
                } else {
                    addSelectedCollectionReasons();
                }

                if (jCheckBoxSpecial.isSelected()) {
                    selectedReasons.add(ReasonEncoder.encodeSpecial(jTextFieldSpecial.getText()));
                }
                dispose();
            }
        });

        JButton cancelButton = new JButton("Cancel");
        cancelButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                selectedReasons = null;
                dispose();
            }
        });

        JPanel buttonPanel = new JPanel();
        buttonPanel.add(okButton);
        buttonPanel.add(cancelButton);

        setLayout(new BorderLayout());
        add(panel, BorderLayout.CENTER);
        add(buttonPanel, BorderLayout.SOUTH);
        setSize(340, 340);
        setLocationRelativeTo(owner);

        updateHolidayComponents();
        if (isSunday) {
            disableCheckBoxes();
        }
        if (hasAutomaticHoliday) {
            for (JCheckBox checkBox : checkBoxes) {
                checkBox.setEnabled(true);
            }
        }
    }

    private void addSelectedCollectionReasons() {
        for (JCheckBox checkBox : checkBoxes) {
            if (checkBox.isSelected()) {
                selectedReasons.add(checkBox.getText());
            }
        }
    }

    private void updateHolidayComponents() {
        boolean automaticHoliday = !jCheckBoxHoliday.isEnabled() && jCheckBoxHoliday.isSelected();
        boolean anySelected = checkBoxes.stream().anyMatch(JCheckBox::isSelected);
        if (!automaticHoliday) {
            jCheckBoxHoliday.setEnabled(!anySelected);
            jTextFieldHoliday.setEnabled(jCheckBoxHoliday.isSelected());
        }
    }

    private void updateCheckBoxComponents() {
        boolean holidaySelected = jCheckBoxHoliday.isSelected();
        for (JCheckBox checkBox : checkBoxes) {
            checkBox.setEnabled(!holidaySelected);
        }
        updateHolidayComponents();
    }

    private void disableCheckBoxes() {
        for (JCheckBox checkBox : checkBoxes) {
            checkBox.setVisible(false);
        }
    }

    public List<String> getSelectedReasons() {
        return selectedReasons;
    }
}
