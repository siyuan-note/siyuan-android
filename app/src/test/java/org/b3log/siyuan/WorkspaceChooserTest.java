/*
 * SiYuan - From thought to insight, with agents
 * Copyright (c) 2020-present, b3log.org
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package org.b3log.siyuan;

import org.json.JSONException;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class WorkspaceChooserTest {
    @Test
    public void preservesGroupedNamesAndExplicitRecentMarker() throws JSONException {
        final List<WorkspaceChooser.Choice> choices = WorkspaceChooser.parseChoices(
                "[{\"name\":\"组一/笔记 + 1\",\"recent\":false},{\"name\":\"A & B/笔记 + 1\",\"recent\":true}]");
        assertEquals("组一/笔记 + 1", choices.get(0).name);
        assertFalse(choices.get(0).recent);
        assertEquals("A & B/笔记 + 1", choices.get(1).name);
        assertTrue(choices.get(1).recent);
        assertTrue(WorkspaceChooser.parseChoices("[]").isEmpty());
    }
}
