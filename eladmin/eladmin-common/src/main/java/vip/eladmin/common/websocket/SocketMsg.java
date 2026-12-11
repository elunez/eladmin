/*
 *  Copyright 2019-2025 Zheng Jie
 *
 *  Licensed under the Apache License, Version 2.0 (the "License");
 *  you may not use this file except in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *  http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 */
package vip.eladmin.common.websocket;

import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @author ZhangHouYing
 * @date 2019-08-10 9:55
 */
@Data
@NoArgsConstructor
public class SocketMsg {
	private String msg;
	private MsgType msgType;
	private Object data;

	public SocketMsg(String msg, MsgType msgType) {
		this.msg = msg;
		this.msgType = msgType;
	}

	public SocketMsg(String msg, MsgType msgType, Object data) {
		this.msg = msg;
		this.msgType = msgType;
		this.data = data;
	}
}
